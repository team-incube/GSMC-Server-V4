package team.incube.gsmc.domain.file

/**
 * 증빙 서류 모아보기 검색 결과 한 페이지.
 */
data class EvidenceDocumentSearchResult(
    val items: List<EvidenceDocument>,
    val totalElements: Long,
    val totalPages: Int,
)
