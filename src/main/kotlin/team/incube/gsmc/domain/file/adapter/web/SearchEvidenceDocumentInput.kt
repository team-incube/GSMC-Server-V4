package team.incube.gsmc.domain.file.adapter.web

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.file.SearchEvidenceDocumentsQuery
import team.incube.gsmc.domain.score.ScoreStatus

/**
 * 증빙 서류 모아보기 GraphQL 입력 DTO입니다.
 */
data class SearchEvidenceDocumentInput(
    val grade: Int? = null,
    val classNumber: Int? = null,
    val categoryType: CategoryType? = null,
    val documentType: String? = null,
    val scoreStatus: ScoreStatus? = null,
    val limit: Int = 20,
    val page: Int = 0,
) {
    fun toQuery(): SearchEvidenceDocumentsQuery =
        SearchEvidenceDocumentsQuery(grade, classNumber, categoryType, documentType, scoreStatus, limit, page)
}
