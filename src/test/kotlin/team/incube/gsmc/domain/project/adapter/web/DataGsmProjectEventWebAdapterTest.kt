package team.incube.gsmc.domain.project.adapter.web

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import jakarta.servlet.http.HttpServletRequest
import team.incube.gsmc.domain.project.port.`in`.ModifyDataGsmProjectCacheUseCase
import tools.jackson.databind.ObjectMapper
import java.io.ByteArrayInputStream
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class DataGsmProjectEventWebAdapterTest :
    BehaviorSpec({
        val secret = "test-secret"
        val useCase = mockk<ModifyDataGsmProjectCacheUseCase>()
        val adapter = DataGsmProjectEventWebAdapter(secret, 65536, ObjectMapper(), useCase)
        val body = """{"id":"evt_test","event":"project.updated","data":{"old":[],"new":[]}}""".toByteArray()

        fun signature(bytes: ByteArray): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(secret.toByteArray(), "HmacSHA256"))
            return "sha256=" + mac.doFinal(bytes).joinToString("") { "%02x".format(it) }
        }

        fun requestOf(bytes: ByteArray): HttpServletRequest {
            val request = mockk<HttpServletRequest>()
            every { request.inputStream } returns
                object : jakarta.servlet.ServletInputStream() {
                    private val delegate = ByteArrayInputStream(bytes)

                    override fun read(): Int = delegate.read()

                    override fun read(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Int = delegate.read(b, off, len)

                    override fun isFinished() = delegate.available() == 0

                    override fun isReady() = true

                    override fun setReadListener(readListener: jakarta.servlet.ReadListener?) = Unit
                }
            return request
        }

        beforeEach {
            clearMocks(useCase)
            every { useCase.execute(any()) } just runs
        }

        Given("서명된 프로젝트 변경 알림이 도착하면") {
            Then("캐시를 무효화하고 성공을 반환한다") {
                adapter.receive(signature(body), requestOf(body)).statusCode.value() shouldBe 204
                verify(exactly = 1) { useCase.execute("evt_test") }
            }
        }

        Given("서명이나 본문이 잘못되면") {
            Then("무효화하지 않는다") {
                adapter.receive(null, requestOf(body)).statusCode.value() shouldBe 401
                adapter.receive(signature(body), requestOf("{}".toByteArray())).statusCode.value() shouldBe 401
                val invalidEvent = """{"id":"evt_test","event":"student.updated"}""".toByteArray()
                adapter.receive(signature(invalidEvent), requestOf(invalidEvent)).statusCode.value() shouldBe 400
                verify(exactly = 0) { useCase.execute(any()) }
            }
        }

        Given("이벤트 비밀값이 설정되지 않으면") {
            Then("요청을 처리하지 않는다") {
                DataGsmProjectEventWebAdapter("", 65536, ObjectMapper(), useCase)
                    .receive(signature(body), requestOf(body))
                    .statusCode
                    .value() shouldBe 503
                verify(exactly = 0) { useCase.execute(any()) }
            }
        }

        Given("요청 본문이 허용 크기를 넘으면") {
            Then("서명을 검증하지 않고 413으로 거부한다") {
                val oversized = ByteArray(10) { 'a'.code.toByte() }
                val smallLimitAdapter = DataGsmProjectEventWebAdapter(secret, 5, ObjectMapper(), useCase)

                smallLimitAdapter.receive(signature(oversized), requestOf(oversized)).statusCode.value() shouldBe 413

                verify(exactly = 0) { useCase.execute(any()) }
            }
        }
    })
