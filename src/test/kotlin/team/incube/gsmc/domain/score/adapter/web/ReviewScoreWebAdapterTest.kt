package team.incube.gsmc.domain.score.adapter.web

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ReviewScoreSearchResult
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.SearchReviewScoresQuery
import team.incube.gsmc.domain.score.port.`in`.SearchReviewScoresUseCase

class ReviewScoreWebAdapterTest :
    BehaviorSpec({
        val useCase = mockk<SearchReviewScoresUseCase>()
        val adapter = ReviewScoreWebAdapter(useCase)

        Given("심사 점수 검색 쿼리를 호출하면") {
            Then("입력을 검색 조건으로 바꿔 유스케이스에 넘기고 페이지 응답으로 변환한다") {
                val captured = slot<SearchReviewScoresQuery>()
                every { useCase.execute(capture(captured)) } returns ReviewScoreSearchResult(emptyList(), 0L, 0)

                val result =
                    adapter.reviewScores(
                        SearchReviewScoreInput(
                            statuses = listOf(ScoreStatus.APPROVED, ScoreStatus.REJECTED, ScoreStatus.APPROVED),
                            grade = 1,
                            classNumber = 2,
                            name = "김",
                            categoryType = CategoryType.AWARD,
                            keyword = "해커톤",
                            limit = 10,
                            page = 1,
                        ),
                    )

                captured.captured shouldBe
                    SearchReviewScoresQuery(
                        statuses = setOf(ScoreStatus.APPROVED, ScoreStatus.REJECTED),
                        grade = 1,
                        classNumber = 2,
                        name = "김",
                        categoryType = CategoryType.AWARD,
                        keyword = "해커톤",
                        limit = 10,
                        page = 1,
                    )
                result.items shouldBe emptyList()
                result.totalElements shouldBe 0
            }

            Then("상태를 생략하면 빈 상태 조건으로 넘긴다") {
                val captured = slot<SearchReviewScoresQuery>()
                every { useCase.execute(capture(captured)) } returns ReviewScoreSearchResult(emptyList(), 0L, 0)

                adapter.reviewScores(SearchReviewScoreInput())

                captured.captured.statuses shouldBe emptySet()
                captured.captured.limit shouldBe 20
                captured.captured.page shouldBe 0
            }
        }
    })
