package team.incube.gsmc.domain.score.adapter.web

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.MemberPendingScore
import team.incube.gsmc.domain.score.RejectedScoreCaseSearchResult
import team.incube.gsmc.domain.score.ScoreCategoryGroup
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.SearchRejectedScoresQuery
import team.incube.gsmc.domain.score.port.`in`.AppendMyScoreOnlyUseCase
import team.incube.gsmc.domain.score.port.`in`.AppendMyScoreWithFileUseCase
import team.incube.gsmc.domain.score.port.`in`.AppendMyScoreWithValueUseCase
import team.incube.gsmc.domain.score.port.`in`.ApproveScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.CancelScoreReviewUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMemberPendingScoresUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyPercentInClassUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyPercentInGradeUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyScoresByCategoryUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyScoresUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyTotalScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchPendingScoresUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchRejectedScoreCasesUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchScoresByCategoryUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchScoresByDgProjectIdUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchTotalScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchTotalScoresUseCase
import team.incube.gsmc.domain.score.port.`in`.ModifyMyScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.RejectScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.RemoveScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.SubmitProjectParticipationUseCase

class ScoreWebAdapterTest :
    BehaviorSpec({
        val useCase = mockk<FetchMemberPendingScoresUseCase>()
        val rejectedUseCase = mockk<FetchRejectedScoreCasesUseCase>()
        val myScoresByCategoryUseCase = mockk<FetchMyScoresByCategoryUseCase>()
        val adapter =
            ScoreWebAdapter(
                mockk<FetchMyScoresUseCase>(),
                mockk<FetchScoreUseCase>(),
                myScoresByCategoryUseCase,
                mockk<FetchScoresByCategoryUseCase>(),
                mockk<FetchMyTotalScoreUseCase>(),
                mockk<FetchTotalScoreUseCase>(),
                mockk<FetchTotalScoresUseCase>(),
                useCase,
                mockk<FetchMyPercentInClassUseCase>(),
                mockk<FetchMyPercentInGradeUseCase>(),
                mockk<FetchScoresByDgProjectIdUseCase>(),
                mockk<FetchPendingScoresUseCase>(),
                rejectedUseCase,
                mockk<AppendMyScoreWithFileUseCase>(),
                mockk<AppendMyScoreWithValueUseCase>(),
                mockk<AppendMyScoreOnlyUseCase>(),
                mockk<SubmitProjectParticipationUseCase>(),
                mockk<ModifyMyScoreUseCase>(),
                mockk<ApproveScoreUseCase>(),
                mockk<RejectScoreUseCase>(),
                mockk<RemoveScoreUseCase>(),
                mockk<CancelScoreReviewUseCase>(),
            )

        Given("회원별 대기 정보 쿼리를 호출하면") {
            Then("입력 ID를 유스케이스에 전달하고 결과를 반환한다") {
                val expected = listOf(MemberPendingScore(1L, 0, null))
                every { useCase.execute(listOf(1L)) } returns expected
                adapter.memberPendingScores(listOf(1L)) shouldBe expected
                verify(exactly = 1) { useCase.execute(listOf(1L)) }
            }
        }

        Given("내 카테고리별 점수 쿼리를 호출하면") {
            Then("status를 유스케이스에 전달하고 인정 점수와 예상 점수를 그대로 반환한다") {
                val expected =
                    listOf(
                        ScoreCategoryGroup(
                            categoryType = CategoryType.AWARD,
                            categoryEnglishName = "Award",
                            categoryKoreanName = "수상경력",
                            recognizedScore = 2,
                            expectedScore = 4,
                            scores = emptyList(),
                        ),
                    )
                every { myScoresByCategoryUseCase.execute(ScoreStatus.PENDING) } returns expected

                val result = adapter.myScoresByCategory(ScoreStatus.PENDING)

                result shouldBe expected
                result.single().expectedScore shouldBe 4
                verify(exactly = 1) { myScoresByCategoryUseCase.execute(ScoreStatus.PENDING) }
            }
        }

        Given("반려 사례 쿼리를 호출하면") {
            Then("입력을 검색 조건으로 바꿔 유스케이스에 전달하고 페이지로 변환한다") {
                val query = SearchRejectedScoresQuery(2026, null, 20, 0)
                every { rejectedUseCase.execute(query) } returns RejectedScoreCaseSearchResult(emptyList(), 3L, 1)

                val payload = adapter.rejectedScoreCases(SearchRejectedScoreCaseInput(year = 2026))

                payload.totalElements shouldBe 3
                payload.totalPages shouldBe 1
                verify(exactly = 1) { rejectedUseCase.execute(query) }
            }
        }
    })
