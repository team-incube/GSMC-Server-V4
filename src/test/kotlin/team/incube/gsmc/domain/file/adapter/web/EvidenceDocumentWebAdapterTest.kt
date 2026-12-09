package team.incube.gsmc.domain.file.adapter.web

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.file.EvidenceDocumentSearchResult
import team.incube.gsmc.domain.file.SearchEvidenceDocumentsQuery
import team.incube.gsmc.domain.file.port.`in`.SearchEvidenceDocumentsUseCase
import team.incube.gsmc.domain.score.ScoreStatus

class EvidenceDocumentWebAdapterTest :
    BehaviorSpec({
        val searchEvidenceDocumentsUseCase = mockk<SearchEvidenceDocumentsUseCase>()
        val webAdapter = EvidenceDocumentWebAdapter(searchEvidenceDocumentsUseCase)

        Given("evidenceDocuments 쿼리를 호출할 때") {
            When("검색 조건을 전달하면") {
                Then("같은 조건으로 UseCase를 호출하고 페이지 응답으로 바꾼다") {
                    val input =
                        SearchEvidenceDocumentInput(
                            grade = 2,
                            classNumber = 1,
                            categoryType = CategoryType.JLPT,
                            documentType = "성적표",
                            scoreStatus = ScoreStatus.PENDING,
                            limit = 10,
                            page = 1,
                        )
                    every {
                        searchEvidenceDocumentsUseCase.execute(
                            SearchEvidenceDocumentsQuery(
                                2,
                                1,
                                setOf(CategoryType.JLPT),
                                "성적표",
                                ScoreStatus.PENDING,
                                10,
                                1,
                            ),
                        )
                    } returns EvidenceDocumentSearchResult(emptyList(), 11L, 2)

                    val result = webAdapter.evidenceDocuments(input)

                    result.totalElements shouldBe 11
                    result.totalPages shouldBe 2
                    result.items shouldBe emptyList()
                }
            }
        }

        Given("카테고리 조건을 만들 때") {
            When("categoryTypes와 deprecated된 categoryType을 함께 보내면") {
                Then("중복 없이 합친다") {
                    SearchEvidenceDocumentInput(
                        categoryType = CategoryType.TOEIC,
                        categoryTypes = listOf(CategoryType.TOEIC, CategoryType.JLPT, CategoryType.JPT),
                    ).toQuery().categoryTypes shouldBe setOf(CategoryType.TOEIC, CategoryType.JLPT, CategoryType.JPT)
                }
            }
            When("둘 다 보내지 않으면") {
                Then("카테고리로 거르지 않는다") {
                    SearchEvidenceDocumentInput().toQuery().categoryTypes shouldBe emptySet()
                }
            }
        }
    })
