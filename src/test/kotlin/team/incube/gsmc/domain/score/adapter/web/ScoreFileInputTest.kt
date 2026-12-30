package team.incube.gsmc.domain.score.adapter.web

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException

class ScoreFileInputTest :
    BehaviorSpec({
        Given("ScoreWithValueAndFileInput.resolveFileIds") {
            When("fileIds를 보내면") {
                Then("fileIds를 돌려준다") {
                    ScoreWithValueAndFileInput(value = "850", fileIds = listOf(1L, 2L)).resolveFileIds() shouldBe
                        listOf(1L, 2L)
                }
            }

            When("기존 클라이언트처럼 fileId만 보내면") {
                Then("파일 하나짜리 목록으로 바꾼다") {
                    ScoreWithValueAndFileInput(value = "850", fileId = 3L).resolveFileIds() shouldBe listOf(3L)
                }
            }

            When("파일을 하나도 보내지 않으면") {
                Then("INVALID_SCORE_FILES 예외가 발생한다") {
                    shouldThrow<GsmcException> { ScoreWithValueAndFileInput(value = "850").resolveFileIds() }
                        .errorCode shouldBe ErrorCode.INVALID_SCORE_FILES
                }
            }

            When("fileId와 fileIds를 함께 보내면") {
                Then("INVALID_SCORE_FILES 예외가 발생한다") {
                    shouldThrow<GsmcException> {
                        ScoreWithValueAndFileInput(value = "850", fileId = 1L, fileIds = listOf(2L)).resolveFileIds()
                    }.errorCode shouldBe ErrorCode.INVALID_SCORE_FILES
                }
            }
        }

        Given("PatchMyScoreInput.toCommand") {
            When("fileIds를 보내면") {
                Then("명령의 fileIds로 전달한다") {
                    PatchMyScoreInput(fileIds = listOf(1L, 2L)).toCommand().fileIds shouldBe listOf(1L, 2L)
                }
            }

            When("fileId만 보내면") {
                Then("파일 하나짜리 목록으로 바꾼다") {
                    PatchMyScoreInput(fileId = 3L).toCommand().fileIds shouldBe listOf(3L)
                }
            }

            When("파일을 보내지 않으면") {
                Then("fileIds는 null이라 기존 파일을 유지한다") {
                    PatchMyScoreInput(value = "900").toCommand().fileIds shouldBe null
                }
            }

            When("fileId와 fileIds를 함께 보내면") {
                Then("INVALID_SCORE_FILES 예외가 발생한다") {
                    shouldThrow<GsmcException> { PatchMyScoreInput(fileId = 1L, fileIds = listOf(2L)).toCommand() }
                        .errorCode shouldBe ErrorCode.INVALID_SCORE_FILES
                }
            }
        }
    })
