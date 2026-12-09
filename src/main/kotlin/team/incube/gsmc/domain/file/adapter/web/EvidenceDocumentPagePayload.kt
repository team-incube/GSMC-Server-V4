package team.incube.gsmc.domain.file.adapter.web

import team.incube.gsmc.domain.file.EvidenceDocument
import team.incube.gsmc.domain.file.EvidenceDocumentSearchResult

/**
 * 증빙 서류 모아보기 GraphQL 응답 DTO입니다.
 */
data class EvidenceDocumentPagePayload(
    val items: List<EvidenceDocument>,
    val totalPages: Int,
    val totalElements: Int,
)

fun EvidenceDocumentSearchResult.toPayload(): EvidenceDocumentPagePayload =
    EvidenceDocumentPagePayload(
        items = items,
        totalPages = totalPages,
        totalElements = totalElements.toInt(),
    )
