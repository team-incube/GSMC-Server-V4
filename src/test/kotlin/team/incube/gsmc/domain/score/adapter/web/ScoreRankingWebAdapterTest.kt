package team.incube.gsmc.domain.score.adapter.web

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreRanking
import team.incube.gsmc.domain.score.ScoreRankingQuery
import team.incube.gsmc.domain.score.port.`in`.FetchScoreRankingUseCase
import team.incube.gsmc.domain.user.User
import team.incube.gsmc.domain.user.UserRole

class ScoreRankingWebAdapterTest :
    BehaviorSpec({
        val fetchScoreRankingUseCase = mockk<FetchScoreRankingUseCase>()
        val webAdapter = ScoreRankingWebAdapter(fetchScoreRankingUseCase)

        Given("scoreRanking 쿼리를 호출할 때") {
            When("조건을 전달하면") {
                Then("UseCase에 조건을 그대로 넘기고 결과를 Payload로 변환한다") {
                    val student = User(1L, "가윤", "s1@gsm.hs.kr", 2, 1, 3, UserRole.STUDENT)
                    every {
                        fetchScoreRankingUseCase.execute(ScoreRankingQuery(2, 1, CategoryType.AWARD))
                    } returns listOf(ScoreRanking(rank = 1, member = student, score = 5))

                    val result = webAdapter.scoreRanking(SearchScoreRankingInput(2, 1, CategoryType.AWARD))

                    result.single().rank shouldBe 1
                    result.single().member.id shouldBe 1L
                    result.single().score shouldBe 5
                }
            }
        }
    })
