package team.incube.gsmc.domain.score

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException

class ScoreFilesTest :
    BehaviorSpec({
        Given("merge") {
            When("fileIds만 보내면") {
                Then("fileIds를 그대로 돌려준다") {
                    ScoreFiles.merge(null, listOf(1L, 2L)) shouldBe listOf(1L, 2L)
                }
            }

            When("fileId만 보내면") {
                Then("파일 하나짜리 목록으로 바꾼다") {
                    ScoreFiles.merge(3L, null) shouldBe listOf(3L)
                }
            }

            When("둘 다 보내지 않으면") {
                Then("null을 돌려준다") {
                    ScoreFiles.merge(null, null) shouldBe null
                }
            }

            When("둘을 함께 보내면") {
                Then("INVALID_SCORE_FILES 예외가 발생한다") {
                    shouldThrow<GsmcException> { ScoreFiles.merge(1L, listOf(2L)) }
                        .errorCode shouldBe ErrorCode.INVALID_SCORE_FILES
                }
            }
        }

        Given("validate") {
            When("중복 없이 1개 이상 5개 이하면") {
                Then("통과한다") {
                    shouldNotThrowAny {
                        ScoreFiles.validate(listOf(1L))
                        ScoreFiles.validate(listOf(1L, 2L, 3L, 4L, 5L))
                    }
                }
            }

            listOf(
                "빈 목록이면" to emptyList(),
                "6개 이상이면" to listOf(1L, 2L, 3L, 4L, 5L, 6L),
                "중복된 ID가 있으면" to listOf(1L, 1L),
            ).forEach { (condition, fileIds) ->
                When(condition) {
                    Then("INVALID_SCORE_FILES 예외가 발생한다") {
                        shouldThrow<GsmcException> { ScoreFiles.validate(fileIds) }
                            .errorCode shouldBe ErrorCode.INVALID_SCORE_FILES
                    }
                }
            }
        }
    })
