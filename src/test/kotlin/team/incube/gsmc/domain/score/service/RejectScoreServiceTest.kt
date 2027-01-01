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
import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreRejectionPersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreReviewHistoryPersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreTotalCacheInvalidationPort
import team.incube.gsmc.domain.score.service.support.ScoreReviewSupport
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDateTime

class RejectScoreServiceTest :
    BehaviorSpec({
        val scorePersistencePort = mockk<ScorePersistencePort>()
        val alertPersistencePort = mockk<AlertPersistencePort>()
        val alertEventPublisherPort = mockk<AlertEventPublisherPort>()
        val scoreTotalCacheInvalidationPort = mockk<ScoreTotalCacheInvalidationPort>()
        val memberUtil = mockk<MemberUtil>()
        val scoreRejectionPersistencePort = mockk<ScoreRejectionPersistencePort>()
        val scoreReviewHistoryPersistencePort = mockk<ScoreReviewHistoryPersistencePort>()
        val service =
            RejectScoreService(
                scorePersistencePort,
                alertPersistencePort,
                alertEventPublisherPort,
                scoreTotalCacheInvalidationPort,
                memberUtil,
                scoreRejectionPersistencePort,
                ScoreReviewSupport(scorePersistencePort, scoreReviewHistoryPersistencePort, memberUtil),
            )

        beforeEach {
            clearAllMocks()
            every { scoreTotalCacheInvalidationPort.invalidate(any()) } just runs
            every { scoreRejectionPersistencePort.save(any()) } answers { firstArg() }
            every { scoreRejectionPersistencePort.updateLatestReasonByScoreId(any(), any()) } just runs
            every { scoreReviewHistoryPersistencePort.save(any()) } answers { firstArg() }
            every { memberUtil.getCurrentUserId() } returns 99L
        }

        fun score(status: ScoreStatus) =
            Score(
                scoreId = 1L,
                userId = 10L,
                category =
                    Category(
                        categoryId = 1,
                        weight = 1,
                        categoryEnglishName = "AWARD",
                        categoryKoreanName = "수상경력",
                        categoryMaximumValue = 10,
                        isAccumulated = true,
                        evidenceType = EvidenceType.EVIDENCE,
                        categoryType = CategoryType.AWARD,
                        calculationType = ScoreCalculationType.COUNT_BASED,
                    ),
                evidence = null,
                files = emptyList(),
                scoreStatus = status,
                activityName = "수상 내역",
                scoreValue = null,
                rejectionReason = null,
                dgProjectId = null,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
            )

        Given("교사 이상 권한으로") {
            When("PENDING 상태의 점수를 거절하면") {
                Then("상태를 REJECTED로, 거절 사유를 함께 저장하고 사유가 포함된 REJECTED 알림을 생성한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every { scorePersistencePort.findByIdForUpdate(1L) } returns score(ScoreStatus.PENDING)
                    every { scorePersistencePort.save(any()) } answers { firstArg() }
                    every { alertPersistencePort.save(any()) } answers { firstArg<Alert>().copy(alertId = 200L) }
                    every { alertEventPublisherPort.publish(any()) } just runs

                    val result = service.execute(1L, "증빙자료가 부족합니다")

                    result shouldBe true
                    verify(exactly = 1) {
                        scorePersistencePort.save(
                            match {
                                it.scoreStatus == ScoreStatus.REJECTED &&
                                    it.rejectionReason == "증빙자료가 부족합니다" &&
                                    it.reviewedAt != null
                            },
                        )
                    }
                    verify(exactly = 1) {
                        alertPersistencePort.save(
                            match<Alert> {
                                it.userId == 10L &&
                                    it.scoreId == 1L &&
                                    it.alertType == AlertType.REJECTED &&
                                    it.content.contains("증빙자료가 부족합니다")
                            },
                        )
                    }
                    verify(exactly = 1) {
                        alertEventPublisherPort.publish(match<Alert> { it.alertId == 200L })
                    }
                    verify(exactly = 1) {
                        scoreRejectionPersistencePort.save(
                            match<ScoreRejection> {
                                it.scoreId == 1L &&
                                    it.categoryType == CategoryType.AWARD &&
                                    it.categoryKoreanName == "수상경력" &&
                                    it.rejectionReason == "증빙자료가 부족합니다"
                            },
                        )
                    }
                }
            }

            When("이미 REJECTED인 점수를 다른 사유로 다시 거절하면") {
                Then("새 사유로 save만 1회 수행하고 알림·publish·캐시 무효화는 스킵한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every {
                        scorePersistencePort.findByIdForUpdate(1L)
                    } returns score(ScoreStatus.REJECTED).copy(rejectionReason = "기존 사유")
                    every { scorePersistencePort.save(any()) } answers { firstArg() }

                    val result = service.execute(1L, "새 사유")

                    result shouldBe true
                    verify(exactly = 1) {
                        scorePersistencePort.save(
                            match { it.scoreStatus == ScoreStatus.REJECTED && it.rejectionReason == "새 사유" },
                        )
                    }
                    verify(exactly = 0) { alertPersistencePort.save(any()) }
                    verify(exactly = 0) { alertEventPublisherPort.publish(any()) }
                    verify(exactly = 0) { scoreTotalCacheInvalidationPort.invalidate(any()) }
                    verify(exactly = 0) { scoreRejectionPersistencePort.save(any()) }
                    verify(exactly = 1) { scoreRejectionPersistencePort.updateLatestReasonByScoreId(1L, "새 사유") }
                }
            }

            When("이미 REJECTED인 점수를 같은 사유로 다시 거절하면") {
                Then("save 없이 no-op이며 알림·publish·캐시 무효화도 스킵한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every {
                        scorePersistencePort.findByIdForUpdate(1L)
                    } returns score(ScoreStatus.REJECTED).copy(rejectionReason = "같은 사유")

                    val result = service.execute(1L, "같은 사유")

                    result shouldBe true
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                    verify(exactly = 0) { alertPersistencePort.save(any()) }
                    verify(exactly = 0) { alertEventPublisherPort.publish(any()) }
                    verify(exactly = 0) { scoreTotalCacheInvalidationPort.invalidate(any()) }
                }
            }

            When("다른 교사가 먼저 반려한 심사 대기 건을 기대 상태 PENDING으로 다시 반려하면") {
                Then("SCORE_REVIEW_CONFLICT 예외로 막고 먼저 남긴 사유를 덮어쓰지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every {
                        scorePersistencePort.findByIdForUpdate(1L)
                    } returns score(ScoreStatus.REJECTED).copy(rejectionReason = "A 교사 사유", version = 1L)

                    val exception =
                        shouldThrow<GsmcException> {
                            service.execute(1L, "B 교사 사유", ReviewScoreCommand(ScoreStatus.PENDING, 0L))
                        }

                    exception.errorCode shouldBe ErrorCode.SCORE_REVIEW_CONFLICT
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                    verify(exactly = 0) { scoreRejectionPersistencePort.updateLatestReasonByScoreId(any(), any()) }
                }
            }

            When("반려 상태에서 사유만 고치며 버전이 바뀐 화면의 값을 보내면") {
                Then("SCORE_REVIEW_CONFLICT 예외로 막는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every {
                        scorePersistencePort.findByIdForUpdate(1L)
                    } returns score(ScoreStatus.REJECTED).copy(rejectionReason = "기존 사유", version = 3L)

                    val exception =
                        shouldThrow<GsmcException> {
                            service.execute(1L, "새 사유", ReviewScoreCommand(ScoreStatus.REJECTED, 2L))
                        }

                    exception.errorCode shouldBe ErrorCode.SCORE_REVIEW_CONFLICT
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                }
            }

            When("반려 상태에서 현재 상태·버전을 확인하고 사유만 고치면") {
                Then("사유를 고친다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every {
                        scorePersistencePort.findByIdForUpdate(1L)
                    } returns score(ScoreStatus.REJECTED).copy(rejectionReason = "기존 사유", version = 3L)
                    every { scorePersistencePort.save(any()) } answers { firstArg() }

                    val result = service.execute(1L, "새 사유", ReviewScoreCommand(ScoreStatus.REJECTED, 3L))

                    result shouldBe true
                    verify(exactly = 1) { scorePersistencePort.save(match { it.rejectionReason == "새 사유" }) }
                    verify(exactly = 1) { scoreRejectionPersistencePort.updateLatestReasonByScoreId(1L, "새 사유") }
                    verify(exactly = 0) { alertPersistencePort.save(any()) }
                }
            }

            When("존재하지 않는 점수를 거절하면") {
                Then("SCORE_NOT_FOUND 예외가 발생한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every { scorePersistencePort.findByIdForUpdate(999L) } returns null

                    val exception = shouldThrow<GsmcException> { service.execute(999L, "사유") }

                    exception.errorCode shouldBe ErrorCode.SCORE_NOT_FOUND
                    verify(exactly = 0) { alertPersistencePort.save(any()) }
                    verify(exactly = 0) { alertEventPublisherPort.publish(any()) }
                }
            }

            When("거절 사유가 500자를 초과하면") {
                Then("INVALID_REJECTION_REASON 예외가 발생하고 조회조차 하지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER

                    val exception = shouldThrow<GsmcException> { service.execute(1L, "가".repeat(501)) }

                    exception.errorCode shouldBe ErrorCode.INVALID_REJECTION_REASON
                    verify(exactly = 0) { scorePersistencePort.findByIdForUpdate(any()) }
                }
            }

            When("거절 사유가 빈 문자열이면") {
                Then("INVALID_REJECTION_REASON 예외가 발생한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER

                    val exception = shouldThrow<GsmcException> { service.execute(1L, "   ") }

                    exception.errorCode shouldBe ErrorCode.INVALID_REJECTION_REASON
                }
            }
        }

        Given("비누적 카테고리의 승인 점수를") {
            val toeicCategory =
                Category(
                    categoryId = 2,
                    weight = 1,
                    categoryEnglishName = "TOEIC",
                    categoryKoreanName = "TOEIC",
                    categoryMaximumValue = 10,
                    isAccumulated = false,
                    evidenceType = EvidenceType.FILE,
                    categoryType = CategoryType.TOEIC,
                    calculationType = ScoreCalculationType.SCORE_BASED,
                    conversionDivisor = 100,
                )

            fun toeicScore(
                scoreId: Long,
                status: ScoreStatus,
            ) = score(status).copy(scoreId = scoreId, category = toeicCategory, version = 5L)

            val correction = ReviewScoreCommand(ScoreStatus.APPROVED, 5L)

            When("확인 값 없이 반려로 정정하면") {
                Then("INVALID_SCORE_REVIEW_INPUT 예외로 막는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every { scorePersistencePort.findByIdForUpdate(2L) } returns toeicScore(2L, ScoreStatus.APPROVED)

                    val exception = shouldThrow<GsmcException> { service.execute(2L, "잘못 승인했습니다") }

                    exception.errorCode shouldBe ErrorCode.INVALID_SCORE_REVIEW_INPUT
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                }
            }

            When("다른 교사가 먼저 처리해 버전이 바뀐 상태에서 반려로 정정하면") {
                Then("SCORE_REVIEW_CONFLICT 예외로 막는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every {
                        scorePersistencePort.findByIdForUpdate(2L)
                    } returns toeicScore(2L, ScoreStatus.APPROVED).copy(version = 6L)

                    val exception = shouldThrow<GsmcException> { service.execute(2L, "잘못 승인했습니다", correction) }

                    exception.errorCode shouldBe ErrorCode.SCORE_REVIEW_CONFLICT
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                }
            }

            When("같은 카테고리에 다른 미승인 신청이 있는 상태에서 반려로 정정하면") {
                Then("SCORE_UNAPPROVED_SUBMISSION_EXISTS 예외로 막고 저장하지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every { scorePersistencePort.findByIdForUpdate(2L) } returns toeicScore(2L, ScoreStatus.APPROVED)
                    every {
                        scorePersistencePort.findUnapprovedByUserIdAndCategoryType(10L, CategoryType.TOEIC)
                    } returns toeicScore(3L, ScoreStatus.PENDING)

                    val exception = shouldThrow<GsmcException> { service.execute(2L, "잘못 승인했습니다", correction) }

                    exception.errorCode shouldBe ErrorCode.SCORE_UNAPPROVED_SUBMISSION_EXISTS
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                }
            }

            When("반려로 정정하면") {
                Then("가장 최근에 밀려난 이전 승인 점수를 APPROVED로 복구한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every { scorePersistencePort.findByIdForUpdate(2L) } returns toeicScore(2L, ScoreStatus.APPROVED)
                    every { scorePersistencePort.save(any()) } answers { firstArg() }
                    every {
                        scorePersistencePort.findUnapprovedByUserIdAndCategoryType(10L, CategoryType.TOEIC)
                    } returns null
                    every {
                        scorePersistencePort.findApprovedByUserIdAndCategoryType(10L, CategoryType.TOEIC)
                    } returns null
                    every {
                        scorePersistencePort.findLatestSupersededByUserIdAndCategoryType(10L, CategoryType.TOEIC)
                    } returns toeicScore(1L, ScoreStatus.SUPERSEDED).copy(supersededAt = LocalDateTime.now())
                    every { alertPersistencePort.save(any()) } answers { firstArg() }
                    every { alertEventPublisherPort.publish(any()) } just runs

                    service.execute(2L, "잘못 승인했습니다", correction) shouldBe true

                    verify(exactly = 1) {
                        scorePersistencePort.save(
                            match {
                                it.scoreId == 1L && it.scoreStatus == ScoreStatus.APPROVED && it.supersededAt == null
                            },
                        )
                    }
                    verify(exactly = 1) {
                        scoreReviewHistoryPersistencePort.save(
                            match {
                                it.fromStatus == ScoreStatus.APPROVED &&
                                    it.toStatus == ScoreStatus.REJECTED &&
                                    it.reason == "잘못 승인했습니다" &&
                                    it.submissionVersion == 5L
                            },
                        )
                    }
                }
            }
        }

        Given("학생 권한으로") {
            When("거절을 시도하면") {
                Then("FORBIDDEN 예외가 발생한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT

                    val exception = shouldThrow<GsmcException> { service.execute(1L, "사유") }

                    exception.errorCode shouldBe ErrorCode.FORBIDDEN
                }
            }
        }
    })
