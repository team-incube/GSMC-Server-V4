package team.incube.gsmc.domain.file

/**
 * 교사가 파일 목록만 보고도 어떤 증빙인지 알 수 있도록 표시용 파일명(`카테고리_서류종류_학번.확장자`)을 만든다.
 *
 * - 서류 종류를 입력하지 않은 파일은 [DEFAULT_DOCUMENT_TYPE]을 쓴다.
 * - 학번은 학년·반·두 자리 번호다. (2학년 1반 5번 → `2105`) 학적 정보가 없으면 학번을 뺀다.
 * - 파일명에 쓸 수 없는 문자와 공백은 `-`로 바꾼다.
 * - 확장자는 원본 파일명에서 가져온다.
 */
object FileDisplayName {
    const val DEFAULT_DOCUMENT_TYPE = "증빙"
    private const val MAX_LENGTH = 255
    private const val MAX_EXTENSION_LENGTH = 10
    private val UNSAFE = Regex("""[\\/:*?"<>|\s_]+""")
    private val EXTENSION = Regex("""^[A-Za-z0-9]{1,$MAX_EXTENSION_LENGTH}$""")

    fun of(
        categoryLabel: String,
        documentType: String?,
        grade: Int?,
        classNumber: Int?,
        number: Int?,
        originalName: String,
    ): String {
        val studentNumber =
            if (grade != null && classNumber != null && number != null) {
                "$grade$classNumber${number.toString().padStart(2, '0')}"
            } else {
                null
            }
        val base =
            listOfNotNull(
                clean(categoryLabel),
                clean(documentType?.takeIf { it.isNotBlank() } ?: DEFAULT_DOCUMENT_TYPE),
                studentNumber,
            ).filter { it.isNotEmpty() }
                .joinToString("_")
        val extension = extensionOf(originalName)?.let { ".$it" }.orEmpty()
        return base.take(MAX_LENGTH - extension.length) + extension
    }

    /** 구분자(`_`)와 겹치지 않도록 밑줄도 `-`로 바꾼다. */
    private fun clean(value: String): String = value.trim().replace(UNSAFE, "-").trim('-')

    /** 원본 파일명의 확장자를 소문자로 돌려준다. 영문·숫자 10자 이하가 아니면 null이다. */
    fun extensionOf(originalName: String): String? =
        originalName
            .substringAfterLast('.', missingDelimiterValue = "")
            .takeIf { it.matches(EXTENSION) }
            ?.lowercase()
}
