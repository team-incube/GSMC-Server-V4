package team.incube.gsmc.domain.file

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreStatus

/**
 * 교사용 증빙 서류 모아보기 검색 조건. null인 조건은 거르지 않는다.
 *
 * @param categoryTypes 카테고리 유형 목록, 하나라도 해당하면 조회하고 비어 있으면 거르지 않음
 * @param documentType 서류 종류, 정확히 같은 값만 조회
 * @param limit 페이지 크기 (1~100)
 * @param page 0부터 시작하는 페이지 번호
 */
data class SearchEvidenceDocumentsQuery(
    val grade: Int? = null,
    val classNumber: Int? = null,
    val categoryTypes: Set<CategoryType> = emptySet(),
    val documentType: String? = null,
    val scoreStatus: ScoreStatus? = null,
    val limit: Int = 20,
    val page: Int = 0,
)
