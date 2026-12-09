package team.incube.gsmc.domain.file.adapter.out.s3

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

class AttachmentContentDispositionTest :
    BehaviorSpec({
        Given("내려받기 Content-Disposition 값을 만들 때") {
            When("공백, 따옴표, 별표가 든 이름이면") {
                Then("대체 이름은 따옴표를 바꾸고, 인코딩 이름은 공백과 별표를 퍼센트 인코딩한다") {
                    AttachmentContentDisposition.of("my \"file\"*.pdf") shouldBe
                        "attachment; filename=\"my _file_*.pdf\"; filename*=UTF-8''my%20%22file%22%2A.pdf"
                }
            }
        }
    })
