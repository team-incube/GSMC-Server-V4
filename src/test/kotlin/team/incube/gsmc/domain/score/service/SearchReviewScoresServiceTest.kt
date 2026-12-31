package team.incube.gsmc.domain.score.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.EvidenceType
import team.incube.gsmc.domain.category.ScoreCalculationType
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.SearchReviewScoresQuery
import team.incube.gsmc.domain.score.port.out.MemberPersistencePort
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.user.User
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDateTime

class SearchReviewScoresServiceTest :
    BehaviorSpec({
        val scorePersistencePort = mockk<ScorePersistencePort>()
        val memberPersistencePort = mockk<MemberPersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service = SearchReviewScoresService(scorePersistencePort, memberPersistencePort, memberUtil)

        beforeEach { clearAllMocks() }

        fun query(
            statuses: Set<ScoreStatus> = emptySet(),
            name: String? = null,
            keyword: String? = null,
            limit: Int = 20,
            page: Int = 0,
        ) = SearchReviewScoresQuery(
            statuses = statuses,
            grade = null,
            classNumber = null,
            name = name,
            categoryType = null,
            keyword = keyword,
            limit = limit,
            page = page,
        )

        fun scoreOf(
            scoreId: Long,
            userId: Long,
            status: ScoreStatus,
            submittedCategoryType: CategoryType? = null,
        ) = Score(
            scoreId = scoreId,
            userId = userId,
            category =
                Category(
                    categoryId = 1,
                    weight = 1,
                    categoryEnglishName = CategoryType.TOEIC.name,
                    categoryKoreanName = "토익",
                    categoryMaximumValue = 10,
                    isAccumulated = false,
                    evidenceType = EvidenceType.FILE,
                    categoryType = CategoryType.TOEIC,
                    calculationType = ScoreCalculationType.SCORE_BASED,
                ),
            evidence = null,
            files = emptyList(),
            scoreStatus = status,
            activityName = null,
            scoreValue = null,
            rejectionReason = if (status == ScoreStatus.REJECTED) "증빙 불충분" else null,
            dgProjectId = null,
            createdAt = LocalDateTime.now(),
            updatedAt = LocalDateTime.now(),
            submittedCategoryType = submittedCategoryType,
        )

        fun userOf(userId: Long) =
            User(
                userId = userId,
                userName = "학생$userId",
                userEmail = "student$userId@gsm.hs.kr",
                userGrade = 1,
                userClassNumber = 2,
                userNumber = userId.toInt(),
                userRole = UserRole.STUDENT,
            )

        Given("학생 권한으로") {
            When("조회하면") {
                Then("FORBIDDEN 예외가 발생하고 조회하지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT

                    shouldThrow<GsmcException> { service.execute(query()) }.errorCode shouldBe ErrorCode.FORBIDDEN
                    verify(exactly = 0) { scorePersistencePort.findAllReviewBySearchCondition(any()) }
                }
            }
        }

        Given("잘못된 조건으로") {
            listOf(
                "INCOMPLETE 상태를 넣으면" to
                    (
                        query(statuses = setOf(ScoreStatus.APPROVED, ScoreStatus.INCOMPLETE)) to
                            ErrorCode.INVALID_REVIEW_STATUS
                    ),
                "이름이 100자를 넘으면" to (query(name = "가".repeat(101)) to ErrorCode.INVALID_SEARCH_TEXT),
                "검색어가 100자를 넘으면" to (query(keyword = "a".repeat(101)) to ErrorCode.INVALID_SEARCH_TEXT),
                "page가 음수이면" to (query(page = -1) to ErrorCode.INVALID_PAGE),
                "limit이 0이면" to (query(limit = 0) to ErrorCode.INVALID_PAGE_SIZE),
                "limit이 101이면" to (query(limit = 101) to ErrorCode.INVALID_PAGE_SIZE),
            ).forEach { (condition, case) ->
                val (invalid, errorCode) = case
                When("교사가 $condition") {
                    Then("${errorCode.name} 예외가 발생하고 조회하지 않는다") {
                        every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER

                        shouldThrow<GsmcException> { service.execute(invalid) }.errorCode shouldBe errorCode
                        verify(exactly = 0) { scorePersistencePort.findAllReviewBySearchCondition(any()) }
                    }
                }
            }
        }

        Given("상태 조건을 비우고 이름·검색어에 공백이 섞인 조건으로") {
            When("교사가 조회하면") {
                Then("대기·승인·반려 전체를 조회하고 이름·검색어는 앞뒤 공백을 지워 넘긴다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    val captured = slot<SearchReviewScoresQuery>()
                    every { scorePersistencePort.findAllReviewBySearchCondition(capture(captured)) } returns emptyList()
                    every { scorePersistencePort.countReviewBySearchCondition(any()) } returns 0L

                    val result = service.execute(query(name = "  김철 ", keyword = " 해커톤  "))

                    captured.captured.statuses shouldBe SearchReviewScoresQuery.REVIEW_STATUSES
                    captured.captured.name shouldBe "김철"
                    captured.captured.keyword shouldBe "해커톤"
                    result.items shouldBe emptyList()
                    result.totalPages shouldBe 0
                    verify(exactly = 0) { memberPersistencePort.findAllByUserIdIn(any()) }
                }
            }

            When("이름·검색어가 공백뿐이면") {
                Then("조건에서 뺀다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    val captured = slot<SearchReviewScoresQuery>()
                    every { scorePersistencePort.findAllReviewBySearchCondition(capture(captured)) } returns emptyList()
                    every { scorePersistencePort.countReviewBySearchCondition(any()) } returns 0L

                    service.execute(query(statuses = setOf(ScoreStatus.REJECTED), name = "   ", keyword = ""))

                    captured.captured.statuses shouldBe setOf(ScoreStatus.REJECTED)
                    captured.captured.name shouldBe null
                    captured.captured.keyword shouldBe null
                }
            }
        }

        Given("승인·반려 점수가 섞여 조회되면") {
            When("교사가 조회하면") {
                Then("점수 소유자를 한 번에 조회해 붙이고 JLPT는 신청 유형으로 표시한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    val approved = scoreOf(1L, 10L, ScoreStatus.APPROVED)
                    val rejected = scoreOf(2L, 11L, ScoreStatus.REJECTED, submittedCategoryType = CategoryType.JLPT)
                    val sameOwner = scoreOf(3L, 10L, ScoreStatus.PENDING)
                    every { scorePersistencePort.findAllReviewBySearchCondition(any()) } returns
                        listOf(approved, rejected, sameOwner)
                    every { scorePersistencePort.countReviewBySearchCondition(any()) } returns 41L
                    every { memberPersistencePort.findAllByUserIdIn(listOf(10L, 11L)) } returns
                        listOf(userOf(10L), userOf(11L))

                    val result = service.execute(query())

                    result.items.map { it.score.scoreId } shouldBe listOf(1L, 2L, 3L)
                    result.items.map { it.member.userId } shouldBe listOf(10L, 11L, 10L)
                    result.items[0].categoryType shouldBe CategoryType.TOEIC
                    result.items[0].categoryKoreanName shouldBe "토익"
                    result.items[1].categoryType shouldBe CategoryType.JLPT
                    result.items[1].categoryKoreanName shouldBe "JLPT"
                    result.items[1].score.rejectionReason shouldBe "증빙 불충분"
                    result.totalElements shouldBe 41L
                    result.totalPages shouldBe 3
                    verify(exactly = 1) { memberPersistencePort.findAllByUserIdIn(listOf(10L, 11L)) }
                }
            }
        }

        Given("점수 소유자가 없으면") {
            When("교사가 조회하면") {
                Then("USER_NOT_FOUND 예외가 발생한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every { scorePersistencePort.findAllReviewBySearchCondition(any()) } returns
                        listOf(scoreOf(1L, 10L, ScoreStatus.APPROVED))
                    every { scorePersistencePort.countReviewBySearchCondition(any()) } returns 1L
                    every { memberPersistencePort.findAllByUserIdIn(listOf(10L)) } returns emptyList()

                    shouldThrow<GsmcException> { service.execute(query()) }.errorCode shouldBe ErrorCode.USER_NOT_FOUND
                }
            }
        }
    })
