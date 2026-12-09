package team.incube.gsmc.domain.score.adapter.web

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreRejectionSearchResult
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery
import team.incube.gsmc.domain.score.port.`in`.SearchScoreRejectionsUseCase

class ScoreRejectionWebAdapterTest :
    BehaviorSpec({
        val searchScoreRejectionsUseCase = mockk<SearchScoreRejectionsUseCase>()
        val webAdapter = ScoreRejectionWebAdapter(searchScoreRejectionsUseCase)

        Given("scoreRejections 쿼리를 호출할 때") {
            When("조건을 전달하면") {
                Then("UseCase에 조건을 넘기고 전체 건수를 Int로 변환해 반환한다") {
                    every {
                        searchScoreRejectionsUseCase.execute(
                            SearchScoreRejectionsQuery(2026, CategoryType.AWARD, 20, 0),
                        )
                    } returns ScoreRejectionSearchResult(emptyList(), 0L, 0)

                    val result = webAdapter.scoreRejections(SearchScoreRejectionInput(2026, CategoryType.AWARD))

                    result shouldBe ScoreRejectionPagePayload(emptyList(), 0, 0)
                }
            }
        }
    })
