package team.incube.gsmc.domain.file.adapter.out.s3

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * 내려받기 응답의 `Content-Disposition` 값을 만든다 (RFC 6266).
 *
 * 한글 파일 이름은 `filename*=UTF-8''...`로 전달하고, 이를 지원하지 않는 클라이언트를 위해 ASCII가 아닌 문자와
 * 따옴표·역슬래시를 `_`로 바꾼 `filename`을 함께 넣는다.
 */
object AttachmentContentDisposition {
    private val NON_ASCII_FALLBACK = Regex("[^\\x20-\\x7E]|[\"\\\\]")

    fun of(fileName: String): String {
        val fallback = fileName.replace(NON_ASCII_FALLBACK, "_")
        val encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20").replace("*", "%2A")
        return "attachment; filename=\"$fallback\"; filename*=UTF-8''$encoded"
    }
}
