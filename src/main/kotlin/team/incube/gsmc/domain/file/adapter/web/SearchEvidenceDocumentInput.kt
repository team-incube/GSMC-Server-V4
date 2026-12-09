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
    val categoryTypes: List<CategoryType>? = null,
    val documentType: String? = null,
    val scoreStatus: ScoreStatus? = null,
    val limit: Int = 20,
    val page: Int = 0,
) {
    /** deprecated된 [categoryType]과 [categoryTypes]를 합쳐 하나의 카테고리 조건으로 만든다. */
    fun toQuery(): SearchEvidenceDocumentsQuery =
        SearchEvidenceDocumentsQuery(
            grade = grade,
            classNumber = classNumber,
            categoryTypes = (categoryTypes.orEmpty() + listOfNotNull(categoryType)).toSet(),
            documentType = documentType,
            scoreStatus = scoreStatus,
            limit = limit,
            page = page,
        )
}
