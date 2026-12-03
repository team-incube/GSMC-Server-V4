package team.incube.gsmc.domain.project.adapter.web

import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import team.incube.gsmc.domain.project.port.`in`.ModifyDataGsmProjectCacheUseCase
import tools.jackson.databind.ObjectMapper
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val READ_BUFFER_SIZE = 8_192

/** 서명된 DataGSM 프로젝트 변경 알림을 수신한다. */
@RestController
class DataGsmProjectEventWebAdapter(
    @param:Value($$"${datagsm.event.secret:}") private val secret: String,
    @param:Value($$"${datagsm.event.max-body-bytes:65536}") private val maxBodyBytes: Int,
    private val objectMapper: ObjectMapper,
    private val modifyDataGsmProjectCacheUseCase: ModifyDataGsmProjectCacheUseCase,
) {
    @PostMapping("/api/events/datagsm/projects")
    fun receive(
        @RequestHeader("X-DataGSM-Signature", required = false) signature: String?,
        request: HttpServletRequest,
    ): ResponseEntity<Void> {
        if (secret.isBlank()) return ResponseEntity.status(503).build()

        // 서명 검증 전에 본문 전체를 메모리에 적재하지 않도록, 읽기 단계에서 바로 크기를 제한한다.
        val body = request.inputStream.readUpTo(maxBodyBytes) ?: return ResponseEntity.status(413).build()

        if (!validSignature(signature, body)) return ResponseEntity.status(401).build()

        val event =
            try {
                objectMapper.readTree(body)
            } catch (_: Exception) {
                return ResponseEntity.badRequest().build()
            }
        val eventId = event.path("id").asText()
        if (event.path("event").asText() != "project.updated" || eventId.isBlank()) {
            return ResponseEntity.badRequest().build()
        }

        modifyDataGsmProjectCacheUseCase.execute(eventId)
        return ResponseEntity.noContent().build()
    }

    /** [limit] 바이트를 넘지 않는 동안만 입력 스트림을 읽는다. 넘으면 전체를 버리고 null을 반환한다. */
    private fun InputStream.readUpTo(limit: Int): ByteArray? {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(READ_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = read(chunk)
            if (read == -1) break
            total += read
            if (total > limit) return null
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    private fun validSignature(
        signature: String?,
        body: ByteArray,
    ): Boolean {
        if (signature == null || !signature.startsWith("sha256=")) return false
        val received = signature.removePrefix("sha256=")
        if (!received.matches(Regex("[0-9a-f]{64}"))) return false
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val expected = mac.doFinal(body).joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(
            received.toByteArray(StandardCharsets.UTF_8),
            expected.toByteArray(StandardCharsets.UTF_8),
        )
    }
}
