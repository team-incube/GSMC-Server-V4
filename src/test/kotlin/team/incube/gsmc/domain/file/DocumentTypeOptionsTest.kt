package team.incube.gsmc.domain.file

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.file.service.FetchDocumentTypeOptionsService

class DocumentTypeOptionsTest :
    BehaviorSpec({
        Given("카테고리별 서류 종류 선택지를 조회할 때") {
            When("모든 카테고리 유형에 대해 조회하면") {
                Then("선택지가 하나 이상 있고 모두 최대 길이 이하이다") {
                    CategoryType.entries.forEach { categoryType ->
                        val options = DocumentTypeOptions.of(categoryType)

                        options.shouldNotBeEmpty()
                        options.forEach { it.length shouldBeLessThanOrEqual DocumentTypeOptions.MAX_LENGTH }
                    }
                }
            }
            When("성적형 카테고리를 조회하면") {
                Then("성적표 선택지를 반환한다") {
                    DocumentTypeOptions.of(CategoryType.TOEIC) shouldBe listOf("성적표", "성적 확인서")
                    DocumentTypeOptions.of(CategoryType.AWARD) shouldBe listOf("상장", "수상 확인서")
                }
            }
            When("서비스로 조회하면") {
                Then("도메인 선택지를 그대로 반환한다") {
                    FetchDocumentTypeOptionsService().execute(CategoryType.VOLUNTEER) shouldBe
                        DocumentTypeOptions.of(CategoryType.VOLUNTEER)
                }
            }
        }
    })
