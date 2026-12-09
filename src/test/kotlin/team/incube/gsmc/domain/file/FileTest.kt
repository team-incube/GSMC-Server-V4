package team.incube.gsmc.domain.file

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

class FileTest :
    BehaviorSpec({
        val file = File(1L, 2L, "key", "원본.pdf", "stored.pdf")

        Given("화면에 보여줄 파일명을 구할 때") {
            When("표시용 파일명이 없으면") {
                Then("원본 파일명을 쓴다") {
                    file.displayName shouldBe "원본.pdf"
                }
            }
            When("표시용 파일명이 있으면") {
                Then("표시용 파일명을 쓴다") {
                    file.copy(fileDisplayName = "TOEIC_성적표_2105.pdf").displayName shouldBe "TOEIC_성적표_2105.pdf"
                }
            }
        }
    })
