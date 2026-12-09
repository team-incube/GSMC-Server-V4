package team.incube.gsmc.domain.file.service

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.file.port.out.FileAccessUrlCachePort
import team.incube.gsmc.domain.file.port.out.FileStoragePort

class GenerateFileDownloadUrlServiceTest :
    BehaviorSpec({
        val fileStoragePort = mockk<FileStoragePort>()
        val fileAccessUrlCachePort = mockk<FileAccessUrlCachePort>()
        val service = GenerateFileDownloadUrlService(fileStoragePort, fileAccessUrlCachePort)
        val submitted = File(1L, 2L, "key-1", "원본.pdf", "stored.pdf", fileDisplayName = "TOEIC_성적표_2105.pdf")

        beforeEach { clearAllMocks() }

        Given("캐시에 같은 파일 이름의 내려받기 URL이 있을 때") {
            When("execute를 호출하면") {
                Then("새로 서명하지 않고 캐싱된 URL을 반환한다") {
                    every { fileAccessUrlCachePort.findAttachment("key-1", "TOEIC_성적표_2105.pdf") } returns "cached"

                    service.execute(submitted) shouldBe "cached"
                    verify(exactly = 0) { fileStoragePort.createPresignedAttachmentUrl(any(), any()) }
                }
            }
        }

        Given("캐시가 없을 때") {
            When("표시용 파일 이름이 있으면") {
                Then("표시용 파일 이름으로 서명해 캐싱하고 반환한다") {
                    every { fileAccessUrlCachePort.findAttachment("key-1", "TOEIC_성적표_2105.pdf") } returns null
                    every { fileStoragePort.createPresignedAttachmentUrl("key-1", "TOEIC_성적표_2105.pdf") } returns "new"
                    every { fileAccessUrlCachePort.saveAttachment("key-1", "TOEIC_성적표_2105.pdf", "new") } just runs

                    service.execute(submitted) shouldBe "new"
                    verify(exactly = 1) { fileAccessUrlCachePort.saveAttachment("key-1", "TOEIC_성적표_2105.pdf", "new") }
                }
            }
            When("제출 전이라 표시용 파일 이름이 없으면") {
                Then("원본 파일 이름으로 서명한다") {
                    val draft = submitted.copy(fileDisplayName = null)
                    every { fileAccessUrlCachePort.findAttachment("key-1", "원본.pdf") } returns null
                    every { fileStoragePort.createPresignedAttachmentUrl("key-1", "원본.pdf") } returns "draft"
                    every { fileAccessUrlCachePort.saveAttachment("key-1", "원본.pdf", "draft") } just runs

                    service.execute(draft) shouldBe "draft"
                }
            }
        }
    })
