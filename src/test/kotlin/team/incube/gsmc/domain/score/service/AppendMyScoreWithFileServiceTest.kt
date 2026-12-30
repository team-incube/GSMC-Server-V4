package team.incube.gsmc.domain.score.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.EvidenceType
import team.incube.gsmc.domain.category.ScoreCalculationType
import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.file.port.out.FilePersistencePort
import team.incube.gsmc.domain.score.ActivityPeriodPolicy
import team.incube.gsmc.domain.score.AwardCompetitionType
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.port.out.MemberPersistencePort
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreTotalCacheInvalidationPort
import team.incube.gsmc.domain.score.service.support.ActivityPeriodValidator
import team.incube.gsmc.domain.score.service.support.AppendScoreSupport
import team.incube.gsmc.domain.score.service.support.ScoreFileLinkSupport
import team.incube.gsmc.domain.user.User
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDate
import java.time.LocalDateTime

class AppendMyScoreWithFileServiceTest :
    BehaviorSpec({
        val appendScoreSupport = mockk<AppendScoreSupport>()
        val scorePersistencePort = mockk<ScorePersistencePort>()
        val filePersistencePort = mockk<FilePersistencePort>()
        val scoreTotalCacheInvalidationPort = mockk<ScoreTotalCacheInvalidationPort>()
        val memberPersistencePort = mockk<MemberPersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service =
            AppendMyScoreWithFileService(
                appendScoreSupport = appendScoreSupport,
                scorePersistencePort = scorePersistencePort,
                scoreFileLinkSupport = ScoreFileLinkSupport(filePersistencePort, memberUtil),
                scoreTotalCacheInvalidationPort = scoreTotalCacheInvalidationPort,
                activityPeriodValidator = ActivityPeriodValidator(memberPersistencePort),
                memberUtil = memberUtil,
            )

        beforeEach {
            clearAllMocks()
            every { filePersistencePort.refreshDisplayNamesByScoreId(any()) } just runs
            every { filePersistencePort.refreshDisplayNamesByEvidenceId(any()) } just runs
            every { scoreTotalCacheInvalidationPort.invalidate(any()) } just runs
        }

        val userId = 1L

        fun student(grade: Int?) =
            User(
                userId = userId,
                userName = "학생",
                userEmail = "s@gsm.hs.kr",
                userGrade = grade,
                userClassNumber = 1,
                userNumber = 1,
                userRole = UserRole.STUDENT,
            )

        fun category(calculationType: ScoreCalculationType) =
            Category(
                categoryId = 1,
                weight = 2,
                categoryEnglishName = "CERTIFICATE",
                categoryKoreanName = "자격증",
                categoryMaximumValue = 14,
                isAccumulated = true,
                evidenceType = EvidenceType.FILE,
                categoryType = CategoryType.CERTIFICATE,
                calculationType = calculationType,
            )

        fun file(
            fileId: Long,
            ownerId: Long = userId,
        ) = File(
            fileId = fileId,
            userId = ownerId,
            fileKey = "https://example.com/$fileId",
            fileOriginalName = "cert.png",
            fileStoredName = "stored-$fileId.png",
        )

        fun freshScore(category: Category) =
            Score(
                scoreId = 0,
                userId = userId,
                category = category,
                evidence = null,
                files = emptyList(),
                scoreStatus = ScoreStatus.PENDING,
                activityName = null,
                scoreValue = null,
                rejectionReason = null,
                dgProjectId = null,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
            )

        Given("SCORE_BASED 카테고리에 새로 제출할 때") {
            When("숫자 값과 파일을 첨부하면") {
                Then("scoreValue에 저장되고 파일이 연결된다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(10L)) } returns listOf(file(10L))
                    every { appendScoreSupport.parseScoreValue("850", cat) } returns 850
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns freshScore(cat)
                    val savedSlot = slot<Score>()
                    every { scorePersistencePort.save(capture(savedSlot)) } answers
                        { savedSlot.captured.copy(scoreId = 100L) }
                    every { filePersistencePort.linkToScore(10L, 100L) } just runs

                    val result = service.execute(CategoryType.CERTIFICATE, "850", listOf(10L))

                    result.scoreId shouldBe 100L
                    result.scoreValue shouldBe 850
                    result.activityName shouldBe null
                    result.scoreStatus shouldBe ScoreStatus.PENDING
                    verify(exactly = 1) { filePersistencePort.linkToScore(10L, 100L) }
                    verify(exactly = 1) { filePersistencePort.refreshDisplayNamesByScoreId(100L) }
                }
            }
        }

        Given("SCORE_BASED 카테고리에 허용 범위 밖의 값으로 제출할 때") {
            When("값 검증에 실패하면") {
                Then("INVALID_SCORE_VALUE를 반환하고 기존 파일 연결 해제·저장·새 파일 연결을 하지 않는다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(10L)) } returns listOf(file(10L))
                    every { appendScoreSupport.parseScoreValue("-1", cat) } throws
                        GsmcException(ErrorCode.INVALID_SCORE_VALUE)

                    val exception =
                        shouldThrow<GsmcException> { service.execute(CategoryType.CERTIFICATE, "-1", listOf(10L)) }

                    exception.errorCode shouldBe ErrorCode.INVALID_SCORE_VALUE
                    verify(exactly = 0) { appendScoreSupport.findOrCreateScore(any(), any()) }
                    verify(exactly = 0) { filePersistencePort.unlinkFromScore(any()) }
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                    verify(exactly = 0) { filePersistencePort.linkToScore(any(), any()) }
                }
            }
        }

        Given("JLPT/JPT처럼 TOEIC과 카테고리 행을 공유하는 시험을 제출할 때") {
            val toeicCategory =
                Category(
                    categoryId = 3,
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

            When("JLPT로 제출하면") {
                Then("category는 TOEIC이지만 submittedCategoryType에 JLPT가 감사 추적용으로 남는다") {
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.JLPT, EvidenceType.FILE) } returns
                        toeicCategory
                    every { filePersistencePort.findAllByIdIn(listOf(30L)) } returns listOf(file(30L))
                    every { appendScoreSupport.parseScoreValue("800", toeicCategory) } returns 8
                    every {
                        appendScoreSupport.findOrCreateScore(userId, toeicCategory)
                    } returns freshScore(toeicCategory)
                    every { scorePersistencePort.save(any()) } answers { firstArg<Score>().copy(scoreId = 200L) }
                    every { filePersistencePort.linkToScore(30L, 200L) } just runs

                    val result = service.execute(CategoryType.JLPT, "800", listOf(30L))

                    result.category.categoryType shouldBe CategoryType.TOEIC
                    result.submittedCategoryType shouldBe CategoryType.JLPT
                }
            }

            When("JPT로 제출하면") {
                Then("category는 TOEIC이지만 submittedCategoryType에 JPT가 감사 추적용으로 남는다") {
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.JPT, EvidenceType.FILE) } returns
                        toeicCategory
                    every { filePersistencePort.findAllByIdIn(listOf(31L)) } returns listOf(file(31L))
                    every { appendScoreSupport.parseScoreValue("900", toeicCategory) } returns 9
                    every {
                        appendScoreSupport.findOrCreateScore(userId, toeicCategory)
                    } returns freshScore(toeicCategory)
                    every { scorePersistencePort.save(any()) } answers { firstArg<Score>().copy(scoreId = 201L) }
                    every { filePersistencePort.linkToScore(31L, 201L) } just runs

                    val result = service.execute(CategoryType.JPT, "900", listOf(31L))

                    result.category.categoryType shouldBe CategoryType.TOEIC
                    result.submittedCategoryType shouldBe CategoryType.JPT
                }
            }

            When("TOEIC을 직접 제출하면") {
                Then("submittedCategoryType은 중복이라 null로 남는다") {
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.TOEIC, EvidenceType.FILE) } returns
                        toeicCategory
                    every { filePersistencePort.findAllByIdIn(listOf(32L)) } returns listOf(file(32L))
                    every { appendScoreSupport.parseScoreValue("950", toeicCategory) } returns 10
                    every {
                        appendScoreSupport.findOrCreateScore(userId, toeicCategory)
                    } returns freshScore(toeicCategory)
                    every { scorePersistencePort.save(any()) } answers { firstArg<Score>().copy(scoreId = 202L) }
                    every { filePersistencePort.linkToScore(32L, 202L) } just runs

                    val result = service.execute(CategoryType.TOEIC, "950", listOf(32L))

                    result.submittedCategoryType shouldBe null
                }
            }
        }

        Given("봉사활동처럼 자체 카테고리 행을 갖는 시간 기반 활동을 파일과 함께 제출할 때") {
            When("증빙 파일과 시간을 첨부하면") {
                Then("scoreValue에 시간이 그대로 저장되고 submittedCategoryType은 null이다") {
                    val volunteerCategory =
                        Category(
                            categoryId = 4,
                            weight = 1,
                            categoryEnglishName = "Volunteer",
                            categoryKoreanName = "봉사활동",
                            categoryMaximumValue = 10,
                            isAccumulated = true,
                            evidenceType = EvidenceType.FILE,
                            categoryType = CategoryType.VOLUNTEER,
                            calculationType = ScoreCalculationType.SCORE_BASED,
                        )
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.VOLUNTEER, EvidenceType.FILE) } returns
                        volunteerCategory
                    every { filePersistencePort.findAllByIdIn(listOf(40L)) } returns listOf(file(40L))
                    every { appendScoreSupport.parseScoreValue("3", volunteerCategory) } returns 3
                    every {
                        appendScoreSupport.findOrCreateScore(userId, volunteerCategory)
                    } returns freshScore(volunteerCategory)
                    every { scorePersistencePort.save(any()) } answers { firstArg<Score>().copy(scoreId = 203L) }
                    every { filePersistencePort.linkToScore(40L, 203L) } just runs
                    every { memberPersistencePort.findByUserId(userId) } returns student(2)

                    val result = service.execute(CategoryType.VOLUNTEER, "3", listOf(40L), LocalDate.of(2026, 5, 1))

                    result.scoreValue shouldBe 3
                    result.submittedCategoryType shouldBe null
                }
            }
        }

        Given("당해연도 카테고리(수상경력)를 파일과 함께 제출할 때") {
            val awardCategory =
                Category(
                    categoryId = 8,
                    weight = 1,
                    categoryEnglishName = "Award",
                    categoryKoreanName = "수상경력",
                    categoryMaximumValue = 10,
                    isAccumulated = true,
                    evidenceType = EvidenceType.FILE,
                    categoryType = CategoryType.AWARD,
                    calculationType = ScoreCalculationType.COUNT_BASED,
                )

            fun stubAwardSubmission(grade: Int?) {
                every { memberUtil.getCurrentUserId() } returns userId
                every { appendScoreSupport.resolveCategory(CategoryType.AWARD, EvidenceType.FILE) } returns
                    awardCategory
                every { filePersistencePort.findAllByIdIn(listOf(50L)) } returns listOf(file(50L))
                every { appendScoreSupport.findOrCreateScore(userId, awardCategory) } returns freshScore(awardCategory)
                every { scorePersistencePort.save(any()) } answers { firstArg<Score>().copy(scoreId = 500L) }
                every { filePersistencePort.linkToScore(50L, 500L) } just runs
                every { memberPersistencePort.findByUserId(userId) } returns student(grade)
            }

            When("2학년이 인정 기간 종료일의 활동일을 입력하면") {
                Then("활동일과 정책 버전을 함께 저장하고 파일을 연결한다") {
                    stubAwardSubmission(grade = 2)

                    val result =
                        service.execute(
                            CategoryType.AWARD,
                            "교내 해커톤 대상",
                            listOf(50L),
                            LocalDate.of(2026, 12, 31),
                        )

                    result.activityDate shouldBe LocalDate.of(2026, 12, 31)
                    result.activityPeriodPolicyVersion shouldBe ActivityPeriodPolicy.VERSION
                    result.scoreStatus shouldBe ScoreStatus.PENDING
                    verify(exactly = 1) { filePersistencePort.linkToScore(50L, 500L) }
                }
            }

            When("2학년이 인정 기간 시작일 하루 전(2025년 활동)의 활동일을 입력하면") {
                Then("ACTIVITY_DATE_OUT_OF_PERIOD 예외가 발생하고 저장·파일 연결을 하지 않는다") {
                    stubAwardSubmission(grade = 2)

                    val exception =
                        shouldThrow<GsmcException> {
                            service.execute(CategoryType.AWARD, "교내 해커톤 대상", listOf(50L), LocalDate.of(2026, 1, 5))
                        }

                    exception.errorCode shouldBe ErrorCode.ACTIVITY_DATE_OUT_OF_PERIOD
                    verify(exactly = 0) { appendScoreSupport.findOrCreateScore(any(), any()) }
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                    verify(exactly = 0) { filePersistencePort.linkToScore(any(), any()) }
                }
            }

            When("활동일을 입력하지 않으면") {
                Then("프론트 대응 전까지는 거절하지 않고 활동일·정책 버전 없이 저장한 뒤 파일을 연결한다") {
                    stubAwardSubmission(grade = 2)

                    val result = service.execute(CategoryType.AWARD, "교내 해커톤 대상", listOf(50L))

                    result.activityDate shouldBe null
                    result.activityPeriodPolicyVersion shouldBe null
                    result.scoreStatus shouldBe ScoreStatus.PENDING
                    verify(exactly = 1) { filePersistencePort.linkToScore(50L, 500L) }
                }
            }

            When("대회 종류를 함께 입력하면") {
                Then("대회 종류를 저장한다") {
                    stubAwardSubmission(grade = 2)

                    val result =
                        service.execute(
                            CategoryType.AWARD,
                            "교내 해커톤 대상",
                            listOf(50L),
                            LocalDate.of(2026, 5, 1),
                            AwardCompetitionType.SCHOOL_HACKATHON,
                        )

                    result.competitionType shouldBe AwardCompetitionType.SCHOOL_HACKATHON
                    result.scoreStatus shouldBe ScoreStatus.PENDING
                    verify(exactly = 1) {
                        scorePersistencePort.save(match { it.competitionType == AwardCompetitionType.SCHOOL_HACKATHON })
                    }
                }
            }

            When("대회 종류를 입력하지 않으면") {
                Then("프론트 대응 전까지는 거절하지 않고 대회 종류 없이 저장한다") {
                    stubAwardSubmission(grade = 2)

                    val result = service.execute(CategoryType.AWARD, "교내 해커톤 대상", listOf(50L), LocalDate.of(2026, 5, 1))

                    result.competitionType shouldBe null
                    result.scoreStatus shouldBe ScoreStatus.PENDING
                }
            }

            When("학년 정보가 없는 사용자가 제출하면") {
                Then("ACTIVITY_PERIOD_UNDEFINED_GRADE 예외가 발생하고 저장하지 않는다") {
                    stubAwardSubmission(grade = null)

                    val exception =
                        shouldThrow<GsmcException> {
                            service.execute(CategoryType.AWARD, "교내 해커톤 대상", listOf(50L), LocalDate.of(2026, 5, 1))
                        }

                    exception.errorCode shouldBe ErrorCode.ACTIVITY_PERIOD_UNDEFINED_GRADE
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                }
            }
        }

        Given("수상경력이 아닌 카테고리에 대회 종류를 입력할 때") {
            When("제출하면") {
                Then("COMPETITION_TYPE_NOT_ALLOWED 예외가 발생하고 파일 조회·저장·파일 연결을 하지 않는다") {
                    val cat = category(ScoreCalculationType.COUNT_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat

                    val exception =
                        shouldThrow<GsmcException> {
                            service.execute(
                                CategoryType.CERTIFICATE,
                                "정보처리기능사",
                                listOf(10L),
                                null,
                                AwardCompetitionType.OFFICIAL_MAJOR_COMPETITION,
                            )
                        }

                    exception.errorCode shouldBe ErrorCode.COMPETITION_TYPE_NOT_ALLOWED
                    verify(exactly = 0) { filePersistencePort.findAllByIdIn(any()) }
                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                    verify(exactly = 0) { filePersistencePort.linkToScore(any(), any()) }
                }
            }
        }

        Given("당해연도가 아닌 누적 카테고리(자격증)를 제출할 때") {
            When("학년별 인정 기간 밖의 활동일을 입력해도") {
                Then("기간 검증 없이 저장하고 활동일만 보존하며 정책 버전은 비워 둔다") {
                    val cat = category(ScoreCalculationType.COUNT_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(10L)) } returns listOf(file(10L))
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns freshScore(cat)
                    every { scorePersistencePort.save(any()) } answers { firstArg<Score>().copy(scoreId = 102L) }
                    every { filePersistencePort.linkToScore(10L, 102L) } just runs

                    val result =
                        service.execute(
                            CategoryType.CERTIFICATE,
                            "정보처리기능사",
                            listOf(10L),
                            LocalDate.of(2023, 7, 1),
                        )

                    result.scoreStatus shouldBe ScoreStatus.PENDING
                    result.activityDate shouldBe LocalDate.of(2023, 7, 1)
                    result.activityPeriodPolicyVersion shouldBe null
                    verify(exactly = 0) { memberPersistencePort.findByUserId(any()) }
                }
            }
        }

        Given("COUNT_BASED 카테고리에 새로 제출할 때") {
            When("텍스트 값과 파일을 첨부하면") {
                Then("activityName에 저장된다") {
                    val cat = category(ScoreCalculationType.COUNT_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(10L)) } returns listOf(file(10L))
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns freshScore(cat)
                    every { scorePersistencePort.save(any()) } answers { firstArg<Score>().copy(scoreId = 101L) }
                    every { filePersistencePort.linkToScore(10L, 101L) } just runs

                    val result = service.execute(CategoryType.CERTIFICATE, "정보처리기사", listOf(10L))

                    result.activityName shouldBe "정보처리기사"
                    result.scoreValue shouldBe null
                    verify(exactly = 0) { appendScoreSupport.parseScoreValue(any(), any()) }
                }
            }
        }

        Given("첨부하려는 파일이 존재하지 않을 때") {
            When("제출하면") {
                Then("FILE_NOT_FOUND 예외가 발생한다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(999L)) } returns emptyList()
                    every { appendScoreSupport.parseScoreValue("850", cat) } returns 850
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns freshScore(cat)

                    val exception =
                        shouldThrow<GsmcException> { service.execute(CategoryType.CERTIFICATE, "850", listOf(999L)) }

                    exception.errorCode shouldBe ErrorCode.FILE_NOT_FOUND
                }
            }
        }

        Given("첨부하려는 파일이 본인 소유가 아닐 때") {
            When("제출하면") {
                Then("FORBIDDEN 예외가 발생한다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(10L)) } returns listOf(file(10L, ownerId = 999L))
                    every { appendScoreSupport.parseScoreValue("850", cat) } returns 850
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns freshScore(cat)

                    val exception =
                        shouldThrow<GsmcException> { service.execute(CategoryType.CERTIFICATE, "850", listOf(10L)) }

                    exception.errorCode shouldBe ErrorCode.FORBIDDEN
                }
            }
        }

        Given("다른 점수 또는 근거 자료에 연결된 파일을 새 점수에 연결할 때") {
            When("파일 연결의 조건부 갱신이 실패하면") {
                Then("FILE_ALREADY_LINKED를 반환하고 캐시를 무효화하지 않는다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(10L)) } returns listOf(file(10L))
                    every { appendScoreSupport.parseScoreValue("850", cat) } returns 850
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns freshScore(cat)
                    every { scorePersistencePort.save(any()) } answers { firstArg<Score>().copy(scoreId = 100L) }
                    every { filePersistencePort.linkToScore(10L, 100L) } throws
                        GsmcException(ErrorCode.FILE_ALREADY_LINKED)

                    shouldThrow<GsmcException> {
                        service.execute(CategoryType.CERTIFICATE, "850", listOf(10L))
                    }.errorCode shouldBe ErrorCode.FILE_ALREADY_LINKED

                    verify(exactly = 0) { scoreTotalCacheInvalidationPort.invalidate(any()) }
                }
            }
        }

        Given("REJECTED 상태의 기존 제출이 있고 다른 파일로 재제출할 때") {
            When("제출하면") {
                Then("기존 파일 연결은 해제하고 새 파일을 연결한다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    val existing =
                        freshScore(cat).copy(
                            scoreId = 55L,
                            scoreStatus = ScoreStatus.REJECTED,
                            rejectionReason = "다시 제출하세요",
                            scoreValue = 700,
                            files = listOf(file(15L)),
                        )
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(20L)) } returns listOf(file(20L))
                    every { appendScoreSupport.parseScoreValue("900", cat) } returns 900
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns existing
                    every { filePersistencePort.unlinkFromScore(15L) } just runs
                    every { scorePersistencePort.save(any()) } answers { firstArg() }
                    every { filePersistencePort.linkToScore(20L, 55L) } just runs

                    val result = service.execute(CategoryType.CERTIFICATE, "900", listOf(20L))

                    result.scoreStatus shouldBe ScoreStatus.PENDING
                    result.rejectionReason shouldBe null
                    result.scoreValue shouldBe 900
                    verify(exactly = 1) { filePersistencePort.unlinkFromScore(15L) }
                    verify(exactly = 1) { filePersistencePort.linkToScore(20L, 55L) }
                }
            }
        }

        Given("REJECTED 상태의 기존 제출을 같은 파일로 재제출할 때") {
            When("제출하면") {
                Then("파일 연결/해제를 다시 호출하지 않는다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    val existing =
                        freshScore(cat).copy(
                            scoreId = 55L,
                            scoreStatus = ScoreStatus.REJECTED,
                            rejectionReason = "다시 제출하세요",
                            scoreValue = 700,
                            files = listOf(file(20L)),
                        )
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(20L)) } returns listOf(file(20L))
                    every { appendScoreSupport.parseScoreValue("900", cat) } returns 900
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns existing
                    every { scorePersistencePort.save(any()) } answers { firstArg() }

                    val result = service.execute(CategoryType.CERTIFICATE, "900", listOf(20L))

                    result.scoreStatus shouldBe ScoreStatus.PENDING
                    verify(exactly = 0) { filePersistencePort.unlinkFromScore(any()) }
                    verify(exactly = 0) { filePersistencePort.linkToScore(any(), any()) }
                }
            }
        }

        Given("파일을 여러 개 첨부해 새로 제출할 때") {
            When("파일 3개를 보내면") {
                Then("모든 파일을 연결하고 파일 ID 오름차순으로 돌려준다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(12L, 10L, 11L)) } returns
                        listOf(file(10L), file(11L), file(12L))
                    every { appendScoreSupport.parseScoreValue("850", cat) } returns 850
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns freshScore(cat)
                    every { scorePersistencePort.save(any()) } answers { firstArg<Score>().copy(scoreId = 100L) }
                    every { filePersistencePort.linkToScore(any(), 100L) } just runs

                    val result = service.execute(CategoryType.CERTIFICATE, "850", listOf(12L, 10L, 11L))

                    result.files.map { it.fileId } shouldBe listOf(10L, 11L, 12L)
                    verify(exactly = 1) { filePersistencePort.linkToScore(10L, 100L) }
                    verify(exactly = 1) { filePersistencePort.linkToScore(11L, 100L) }
                    verify(exactly = 1) { filePersistencePort.linkToScore(12L, 100L) }
                    verify(exactly = 1) { filePersistencePort.refreshDisplayNamesByScoreId(100L) }
                }
            }
        }

        Given("파일 목록이 규칙을 어길 때") {
            listOf(
                "빈 목록이면" to emptyList(),
                "6개를 보내면" to listOf(1L, 2L, 3L, 4L, 5L, 6L),
                "같은 파일을 두 번 보내면" to listOf(10L, 10L),
            ).forEach { (condition, fileIds) ->
                When(condition) {
                    Then("INVALID_SCORE_FILES를 반환하고 저장하지 않는다") {
                        val cat = category(ScoreCalculationType.SCORE_BASED)
                        every { memberUtil.getCurrentUserId() } returns userId
                        every {
                            appendScoreSupport.resolveCategory(
                                CategoryType.CERTIFICATE,
                                EvidenceType.FILE,
                            )
                        } returns
                            cat
                        every { appendScoreSupport.parseScoreValue("850", cat) } returns 850
                        every { appendScoreSupport.findOrCreateScore(userId, cat) } returns freshScore(cat)

                        shouldThrow<GsmcException> {
                            service.execute(CategoryType.CERTIFICATE, "850", fileIds)
                        }.errorCode shouldBe ErrorCode.INVALID_SCORE_FILES

                        verify(exactly = 0) { filePersistencePort.findAllByIdIn(any()) }
                        verify(exactly = 0) { scorePersistencePort.save(any()) }
                    }
                }
            }
        }

        Given("다른 점수에 이미 연결된 파일이 섞여 있을 때") {
            When("제출하면") {
                Then("저장 전에 FILE_ALREADY_LINKED를 반환한다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(10L, 11L)) } returns
                        listOf(file(10L), file(11L).copy(scoreId = 777L))
                    every { appendScoreSupport.parseScoreValue("850", cat) } returns 850
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns freshScore(cat)

                    shouldThrow<GsmcException> {
                        service.execute(CategoryType.CERTIFICATE, "850", listOf(10L, 11L))
                    }.errorCode shouldBe ErrorCode.FILE_ALREADY_LINKED

                    verify(exactly = 0) { scorePersistencePort.save(any()) }
                }
            }
        }

        Given("REJECTED 상태의 기존 제출에 파일 2개가 있고 일부만 바꿔 재제출할 때") {
            When("제출하면") {
                Then("빠진 파일만 연결을 해제하고 새 파일만 연결한다") {
                    val cat = category(ScoreCalculationType.SCORE_BASED)
                    val existing =
                        freshScore(cat).copy(
                            scoreId = 55L,
                            scoreStatus = ScoreStatus.REJECTED,
                            files = listOf(file(15L).copy(scoreId = 55L), file(16L).copy(scoreId = 55L)),
                        )
                    every { memberUtil.getCurrentUserId() } returns userId
                    every { appendScoreSupport.resolveCategory(CategoryType.CERTIFICATE, EvidenceType.FILE) } returns
                        cat
                    every { filePersistencePort.findAllByIdIn(listOf(16L, 20L)) } returns
                        listOf(file(16L).copy(scoreId = 55L), file(20L))
                    every { appendScoreSupport.parseScoreValue("900", cat) } returns 900
                    every { appendScoreSupport.findOrCreateScore(userId, cat) } returns existing
                    every { filePersistencePort.unlinkFromScore(15L) } just runs
                    every { scorePersistencePort.save(any()) } answers { firstArg() }
                    every { filePersistencePort.linkToScore(20L, 55L) } just runs

                    val result = service.execute(CategoryType.CERTIFICATE, "900", listOf(16L, 20L))

                    result.files.map { it.fileId } shouldBe listOf(16L, 20L)
                    verify(exactly = 1) { filePersistencePort.unlinkFromScore(15L) }
                    verify(exactly = 0) { filePersistencePort.unlinkFromScore(16L) }
                    verify(exactly = 1) { filePersistencePort.linkToScore(20L, 55L) }
                    verify(exactly = 0) { filePersistencePort.linkToScore(16L, any()) }
                }
            }
        }
    })
