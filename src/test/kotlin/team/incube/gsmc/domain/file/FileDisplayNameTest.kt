package team.incube.gsmc.domain.file

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldHaveLength

class FileDisplayNameTest :
    BehaviorSpec({
        Given("표시용 파일명을 만들 때") {
            When("카테고리, 서류 종류, 학적, 확장자가 모두 있으면") {
                Then("카테고리_서류종류_학번.확장자로 만들고 번호는 두 자리로 맞춘다") {
                    FileDisplayName.of("TOEIC", "성적표", 2, 1, 5, "My Score.PDF") shouldBe "TOEIC_성적표_2105.pdf"
                }
            }
            When("서류 종류를 입력하지 않았으면") {
                Then("서류종류 자리에 증빙을 쓴다") {
                    FileDisplayName.of("수상경력", null, 1, 3, 12, "award.png") shouldBe "수상경력_증빙_1312.png"
                    FileDisplayName.of("수상경력", "  ", 1, 3, 12, "award.png") shouldBe "수상경력_증빙_1312.png"
                }
            }
            When("파일명에 쓸 수 없는 문자, 공백, 밑줄이 있으면") {
                Then("-로 바꿔 구분자와 겹치지 않게 한다") {
                    FileDisplayName.of("프로젝트 참여", "결과/보고_서", 3, 2, 1, "r.zip") shouldBe "프로젝트-참여_결과-보고-서_3201.zip"
                }
            }
            When("학적 정보가 없거나 확장자가 없으면") {
                Then("학번과 확장자를 뺀다") {
                    FileDisplayName.of("TOEIC", "성적표", null, null, null, "noext") shouldBe "TOEIC_성적표"
                }
            }
            When("확장자 모양이 아니면") {
                Then("확장자로 쓰지 않는다") {
                    FileDisplayName.of("TOEIC", "성적표", 2, 1, 5, "a.tar gz!") shouldBe "TOEIC_성적표_2105"
                }
            }
            When("이름이 255자를 넘으면") {
                Then("확장자를 유지한 채 255자로 자른다") {
                    val name = FileDisplayName.of("TOEIC", "가".repeat(300), 2, 1, 5, "a.pdf")

                    name shouldHaveLength 255
                    name shouldEndWith ".pdf"
                }
            }
        }
    })
