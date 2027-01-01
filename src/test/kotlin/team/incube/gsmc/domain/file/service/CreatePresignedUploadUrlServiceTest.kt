package team.incube.gsmc.domain.file.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import team.incube.gsmc.domain.file.MAX_FILE_SIZE_BYTES
import team.incube.gsmc.domain.file.PresignedUpload
import team.incube.gsmc.domain.file.port.out.FileStoragePort
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.Instant

class CreatePresignedUploadUrlServiceTest :
    BehaviorSpec({
        val fileStoragePort = mockk<FileStoragePort>()
        val memberUtil = mockk<MemberUtil>()
        val service = CreatePresignedUploadUrlService(fileStoragePort, memberUtil)
        val currentUserId = 10L

        beforeEach {
            clearAllMocks()
            every { memberUtil.getCurrentUserId() } returns currentUserId
        }

        Given("업로드용 presigned URL을 발급할 때") {
            When("파일 크기가 최대 허용치를 초과하면") {
                Then("INVALID_FILE_SIZE 예외를 던진다") {
                    val exception =
                        shouldThrow<GsmcException> {
                            service.execute("original.png", MAX_FILE_SIZE_BYTES + 1, "image/png")
                        }

                    exception.errorCode shouldBe ErrorCode.INVALID_FILE_SIZE
                }
            }

            When("파일 크기가 허용 범위 내이면") {
                Then("file/{userId}/ 접두사와 UUID가 포함된 key로 presigned URL을 발급한다") {
                    val keySlot = slot<String>()
                    every {
                        fileStoragePort.createPresignedUploadUrl(capture(keySlot), "image/png", 1024L)
                    } answers {
                        PresignedUpload(
                            key = keySlot.captured,
                            url = "https://s3.example.com/upload",
                            expiresAt = Instant.now(),
                        )
                    }

                    val result = service.execute("original.png", 1024L, "image/png")

                    result.key shouldBe keySlot.captured
                    keySlot.captured.startsWith("file/$currentUserId/") shouldBe true
                    keySlot.captured.endsWith(".png") shouldBe true
                }
            }

            When("원본 파일 이름에 학생 정보가 들어 있으면") {
                Then("key에는 원본 파일 이름 없이 UUID와 확장자만 넣는다") {
                    val keySlot = slot<String>()
                    every {
                        fileStoragePort.createPresignedUploadUrl(capture(keySlot), "application/pdf", 1024L)
                    } answers {
                        PresignedUpload(
                            key = keySlot.captured,
                            url = "https://s3.example.com/upload",
                            expiresAt = Instant.now(),
                        )
                    }

                    service.execute("2105_홍길동_수상.PDF", 1024L, "application/pdf")

                    keySlot.captured shouldMatch Regex("^file/$currentUserId/[0-9a-f-]{36}\\.pdf$")
                    keySlot.captured shouldNotContain "홍길동"
                    keySlot.captured shouldNotContain "2105"
                }
            }

            When("원본 파일 이름에 쓸 수 있는 확장자가 없으면") {
                Then("확장자 없이 UUID만 넣는다") {
                    val keySlot = slot<String>()
                    every {
                        fileStoragePort.createPresignedUploadUrl(capture(keySlot), "application/octet-stream", 1024L)
                    } answers {
                        PresignedUpload(
                            key = keySlot.captured,
                            url = "https://s3.example.com/upload",
                            expiresAt = Instant.now(),
                        )
                    }

                    service.execute("홍길동 증빙", 1024L, "application/octet-stream")

                    keySlot.captured shouldMatch Regex("^file/$currentUserId/[0-9a-f-]{36}$")
                }
            }
        }
    })
