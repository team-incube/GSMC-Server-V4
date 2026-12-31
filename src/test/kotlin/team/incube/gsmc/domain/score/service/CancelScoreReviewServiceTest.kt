package team.incube.gsmc.domain.score.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import team.incube.gsmc.domain.alert.Alert
import team.incube.gsmc.domain.alert.AlertType
import team.incube.gsmc.domain.alert.port.out.AlertEventPublisherPort
import team.incube.gsmc.domain.alert.port.out.AlertPersistencePort
import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.EvidenceType
import team.incube.gsmc.domain.category.ScoreCalculationType
import team.incube.gsmc.domain.score.ReviewScoreCommand
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreReviewHistory
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreReviewHistoryPersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreTotalCacheInvalidationPort
import team.incube.gsmc.domain.score.service.support.ScoreReviewSupport
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDateTime

class CancelScoreReviewServiceTest :
    BehaviorSpec({
        val scorePersistencePort = mockk<ScorePersistencePort>()
        val alertPersistencePort = mockk<AlertPersistencePort>()
        val alertEventPublisherPort = mockk<AlertEventPublisherPort>()
        val scoreTotalCacheInvalidationPort = mockk<ScoreTotalCacheInvalidationPort>()
        val memberUtil = mockk<MemberUtil>()
        val scoreReviewHistoryPersistencePort = mockk<ScoreReviewHistoryPersistencePort>()
        val service =
            CancelScoreReviewService(
                scorePersistencePort,
                alertPersistencePort,
                alertEventPublisherPort,
                scoreTotalCacheInvalidationPort,
                memberUtil,
                ScoreReviewSupport(scorePersistencePort, scoreReviewHistoryPersistencePort, memberUtil),
            )

        beforeEach {
            clearAllMocks()
            every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
            every { memberUtil.getCurrentUserId() } returns 99L
            every { scorePersistencePort.save(any()) } answers { firstArg() }
            every { scoreReviewHistoryPersistencePort.save(any()) } answers { firstArg() }
            every { scoreTotalCacheInvalidationPort.invalidate(any()) } just runs
            every { alertPersistencePort.save(any()) } answers { firstArg<Alert>().copy(alertId = 300L) }
            every { alertEventPublisherPort.publish(any()) } just runs
        }

        fun category(isAccumulated: Boolean) =
            Category(
                categoryId = if (isAccumulated) 1 else 2,
                weight = 1,
                categoryEnglishName = if (isAccumulated) "AWARD" else "TOEIC",
                categoryKoreanName = if (isAccumulated) "수상경력" else "TOEIC",
                categoryMaximumValue = 10,
                isAccumulated = isAccumulated,
                evidenceType = if (isAccumulated) EvidenceType.EVIDENCE else EvidenceType.FILE,
                categoryType = if (isAccumulated) CategoryType.AWARD else CategoryType.TOEIC,
                calculationType =
                    if (isAccumulated) ScoreCalculationType.COUNT_BASED else ScoreCalculationType.SCORE_BASED,
                conversionDivisor = if (isAccumulated) 1 else 100,
            )

        fun score(
            status: ScoreStatus,
            scoreId: Long = 1L,
            isAccumulated: Boolean = true,
        ) = Score(
            scoreId = scoreId,
            userId = 10L,
            category = category(isAccumulated),
            evidence = null,
            files = emptyList(),
            scoreStatus = status,
            activityName = "활동",
            scoreValue = 5,
            rejectionReason = if (status == ScoreStatus.REJECTED) "기존 반려 사유" else null,
            dgProjectId = null,
            createdAt = LocalDateTime.now(),
            updatedAt = LocalDateTime.now(),
            reviewedAt = LocalDateTime.of(2026, 12, 1, 9, 0),
            version = 2L,
        )

        fun cancel(
            status: ScoreStatus,
            version: Long = 2L,
            reason: String? = "잘못 심사했습니다",
        ) = ReviewScoreCommand(status, version, reason)

        Given("반려된 점수의 심사를 취소하면") {
            When("확인한 상태·버전이 최신 값과 같으면") {
                Then("PENDING으로 되돌리고 현재 반려 사유만 지우며 이력·캐시 무효화·알림을 처리한다") {
                    every { scorePersistencePort.findByIdForUpdate(1L) } returns score(ScoreStatus.REJECTED)

                    service.execute(1L, cancel(ScoreStatus.REJECTED)) shouldBe true

                    verify(exactly = 1) {
                        scorePersistencePort.save(
                            match {
                                it.scoreStatus == ScoreStatus.PENDING &&
                                    it.rejectionReason == null &&
                                    it.reviewedAt == LocalDateTime.of(2026, 12, 1, 9, 0)
                            },
                        )
                    }
                    verify(exactly = 1) {
                        scoreReviewHistoryPersistencePort.save(
                            match<ScoreReviewHistory> {
                                it.fromStatus == ScoreStatus.REJECTED &&
                                    it.toStatus == ScoreStatus.PENDING &&
                                    it.actorId == 99L &&
                                    it.reason == "잘못 심사했습니다" &&
                                    it.submissionVersion == 2L
                            },
                        )
                    }
                    verify(exactly = 1) { scoreTotalCacheInvalidationPort.invalidate(10L) }
                    verify(exactly = 1) {
                        alertPersistencePort.save(
                            match<Alert> {
                                it.alertType == AlertType.REVIEW_CANCELLED && it.content.contains("잘못 심사했습니다")
                            },
                        )
                    }
                    verify(exactly = 1) { alertEventPublisherPort.publish(match<Alert> { it.alertId == 300L }) }
                }
            }
        }

        Given("비누적 카테고리의 승인 점수 심사를 취소하면") {
            When("이전 승인 점수가 보존되어 있으면") {
                Then("이전 승인 점수를 APPROVED로 복구한다") {
                    every {
                        scorePersistencePort.findByIdForUpdate(2L)
                    } returns score(ScoreStatus.APPROVED, scoreId = 2L, isAccumulated = false)
                    every {
                        scorePersistencePort.findUnapprovedByUserIdAndCategoryType(10L, CategoryType.TOEIC)
                    } returns null
                    every {
                        scorePersistencePort.findApprovedByUserIdAndCategoryType(10L, CategoryType.TOEIC)
                    } returns null
                    every {
                        scorePersistencePort.findLatestSupersededByUserIdAndCategoryType(10L, CategoryType.TOEIC)
                    } returns score(ScoreStatus.SUPERSEDED, isAccumulated = false)

                    service.execute(2L, cancel(ScoreStatus.APPROVED)) shouldBe true

                    verify(exactly = 1) {
                        scorePersistencePort.save(match { it.scoreId == 2L && it.scoreStatus == ScoreStatus.PENDING })
                    }
                    verify(exactly = 1) {
                        scorePersistencePort.save(match { it.scoreId == 1L && it.scoreStatus == ScoreStatus.APPROVED })
                    }
                }
            }
        }

        Given("오래된 화면에서 심사를 취소하면") {
            When("다른 교사가 먼저 처리해 상태가 바뀌었으면") {
                Then("SCORE_REVIEW_CONFLICT 예외로 막고 저장하지 않는다") {
                    every { scorePersistencePort.findByIdForUpdate(1L) } returns score(ScoreStatus.PENDING)

                    val exception = shouldThrow<GsmcException> { service.execute(1L, cancel(ScoreStatus.APPROVED)) }

                    exception.errorCode shouldBe ErrorCode.SCORE_REVIEW_CONFLICT
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                    verify(exactly = 0) { alertPersistencePort.save(any()) }
                }
            }

            When("학생 재제출 등으로 버전이 바뀌었으면") {
                Then("SCORE_REVIEW_CONFLICT 예외가 발생한다") {
                    every { scorePersistencePort.findByIdForUpdate(1L) } returns score(ScoreStatus.REJECTED)

                    val exception =
                        shouldThrow<GsmcException> { service.execute(1L, cancel(ScoreStatus.REJECTED, version = 1L)) }

                    exception.errorCode shouldBe ErrorCode.SCORE_REVIEW_CONFLICT
                }
            }
        }

        Given("입력이 올바르지 않으면") {
            When("사유가 비어 있으면") {
                Then("INVALID_SCORE_REVIEW_INPUT 예외로 막고 조회하지 않는다") {
                    val exception =
                        shouldThrow<GsmcException> { service.execute(1L, cancel(ScoreStatus.APPROVED, reason = " ")) }

                    exception.errorCode shouldBe ErrorCode.INVALID_SCORE_REVIEW_INPUT
                    verify(exactly = 0) { scorePersistencePort.findByIdForUpdate(any()) }
                }
            }

            When("사유가 500자를 넘으면") {
                Then("INVALID_SCORE_REVIEW_INPUT 예외가 발생한다") {
                    val exception =
                        shouldThrow<GsmcException> {
                            service.execute(1L, cancel(ScoreStatus.APPROVED, reason = "가".repeat(501)))
                        }

                    exception.errorCode shouldBe ErrorCode.INVALID_SCORE_REVIEW_INPUT
                }
            }

            When("확인한 상태가 결정된 상태가 아니면") {
                Then("INVALID_SCORE_REVIEW_INPUT 예외가 발생한다") {
                    val exception = shouldThrow<GsmcException> { service.execute(1L, cancel(ScoreStatus.PENDING)) }

                    exception.errorCode shouldBe ErrorCode.INVALID_SCORE_REVIEW_INPUT
                }
            }
        }

        Given("학생 권한으로") {
            When("심사 취소를 시도하면") {
                Then("FORBIDDEN 예외가 발생하고 조회하지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT

                    val exception = shouldThrow<GsmcException> { service.execute(1L, cancel(ScoreStatus.APPROVED)) }

                    exception.errorCode shouldBe ErrorCode.FORBIDDEN
                    verify(exactly = 0) { scorePersistencePort.findByIdForUpdate(any()) }
                }
            }
        }
    })
