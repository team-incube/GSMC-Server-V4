package team.incube.gsmc.domain.score.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.EvidenceType
import team.incube.gsmc.domain.category.ScoreCalculationType
import team.incube.gsmc.domain.score.RejectedScoreCase
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.SearchRejectedScoresQuery
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDateTime

class FetchRejectedScoreCasesServiceTest :
    BehaviorSpec({
        val scorePersistencePort = mockk<ScorePersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service = FetchRejectedScoreCasesService(scorePersistencePort, memberUtil)

        beforeEach { clearAllMocks() }

        val rejectedAt = LocalDateTime.of(2026, 5, 1, 10, 0)

        fun query(
            limit: Int = 20,
            page: Int = 0,
        ) = SearchRejectedScoresQuery(year = 2026, categoryType = null, limit = limit, page = page)

        fun scoreOf(submittedCategoryType: CategoryType?) =
            Score(
                scoreId = 7,
                userId = 99,
                category =
                    Category(
                        categoryId = 1,
                        weight = 1,
                        categoryEnglishName = CategoryType.TOEIC.name,
                        categoryKoreanName = "토익",
                        categoryMaximumValue = 10,
                        isAccumulated = true,
                        evidenceType = EvidenceType.FILE,
                        categoryType = CategoryType.TOEIC,
                        calculationType = ScoreCalculationType.SCORE_BASED,
                    ),
                evidence = null,
                files = emptyList(),
                scoreStatus = ScoreStatus.REJECTED,
                activityName = "활동",
                scoreValue = null,
                rejectionReason = "증빙 누락",
                dgProjectId = null,
                createdAt = rejectedAt.minusDays(1),
                updatedAt = rejectedAt,
                submittedCategoryType = submittedCategoryType,
            )

        Given("교사가 반려 사례를 조회하면") {
            When("반려 점수가 있을 때") {
                Then("학생 정보 없이 영역·활동명·사유·반려 일시를 돌려주고 페이지 수를 계산한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every { scorePersistencePort.findAllRejectedBySearchCondition(query(limit = 2)) } returns
                        listOf(scoreOf(CategoryType.JLPT))
                    every { scorePersistencePort.countRejectedBySearchCondition(query(limit = 2)) } returns 3L

                    val result = service.execute(query(limit = 2))

                    result.items shouldBe
                        listOf(RejectedScoreCase(7, CategoryType.JLPT, "JLPT", "활동", "증빙 누락", rejectedAt))
                    result.totalElements shouldBe 3L
                    result.totalPages shouldBe 2
                }
            }

            When("페이지 크기가 범위를 벗어나면") {
                Then("INVALID_PAGE_SIZE를 던지고 조회하지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    shouldThrow<GsmcException> { service.execute(query(limit = 101)) }.errorCode shouldBe
                        ErrorCode.INVALID_PAGE_SIZE
                    verify(exactly = 0) { scorePersistencePort.findAllRejectedBySearchCondition(any()) }
                }
            }
        }

        Given("교사 권한이 없으면") {
            Then("FORBIDDEN을 던진다") {
                every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT
                shouldThrow<GsmcException> { service.execute(query()) }.errorCode shouldBe ErrorCode.FORBIDDEN
            }
        }
    })
