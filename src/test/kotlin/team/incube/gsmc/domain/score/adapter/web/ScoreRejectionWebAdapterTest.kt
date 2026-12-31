package team.incube.gsmc.domain.score.adapter.web

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.ScoreRejectionDetail
import team.incube.gsmc.domain.score.ScoreRejectionSearchResult
import team.incube.gsmc.domain.score.ScoreRejectionSnapshot
import team.incube.gsmc.domain.score.ScoreRejectionSnapshotFile
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery
import team.incube.gsmc.domain.score.port.`in`.FetchScoreRejectionUseCase
import team.incube.gsmc.domain.score.port.`in`.SearchScoreRejectionsUseCase
import java.time.LocalDateTime

class ScoreRejectionWebAdapterTest :
    BehaviorSpec({
        val searchScoreRejectionsUseCase = mockk<SearchScoreRejectionsUseCase>()
        val fetchScoreRejectionUseCase = mockk<FetchScoreRejectionUseCase>()
        val webAdapter = ScoreRejectionWebAdapter(searchScoreRejectionsUseCase, fetchScoreRejectionUseCase)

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
            When("검색어를 전달하면") {
                Then("검색어를 UseCase 조건에 담아 넘긴다") {
                    every {
                        searchScoreRejectionsUseCase.execute(SearchScoreRejectionsQuery(null, null, 20, 0, "대회"))
                    } returns ScoreRejectionSearchResult(emptyList(), 0L, 0)

                    webAdapter.scoreRejections(SearchScoreRejectionInput(keyword = "대회")).totalElements shouldBe 0
                }
            }
        }

        Given("scoreRejection 상세 쿼리를 호출할 때") {
            val now = LocalDateTime.of(2026, 5, 1, 10, 0)
            val snapshotFile = ScoreRejectionSnapshotFile(1L, "a.pdf", "성적표")
            val rejection =
                ScoreRejection(
                    3L,
                    7L,
                    CategoryType.AWARD,
                    "수상경력",
                    "교내 대회",
                    "증빙 부족",
                    now,
                    ScoreRejectionSnapshot(null, null, null, null, null, null, listOf(snapshotFile)),
                )

            When("파일이 삭제되고 원본 점수도 없으면") {
                Then("파일은 삭제 표시하고 현재 점수는 null로 반환한다") {
                    every { fetchScoreRejectionUseCase.execute(3L) } returns
                        ScoreRejectionDetail(rejection, listOf(snapshotFile to null), null, null)

                    val result = webAdapter.scoreRejection(3L)

                    result.snapshotAvailable shouldBe true
                    result.files shouldBe listOf(ScoreRejectionSnapshotFilePayload(1L, "a.pdf", "성적표", true, null))
                    result.currentScore shouldBe null
                }
            }
            When("스냅샷이 없는 과거 사례면") {
                Then("snapshotAvailable이 false이고 파일 목록은 비어 있다") {
                    every { fetchScoreRejectionUseCase.execute(3L) } returns
                        ScoreRejectionDetail(rejection.copy(snapshot = null), emptyList(), null, null)

                    val result = webAdapter.scoreRejection(3L)

                    result.snapshotAvailable shouldBe false
                    result.files shouldBe emptyList()
                }
            }
        }
    })
