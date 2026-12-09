package team.incube.gsmc.domain.file

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreStatus

/**
 * 교사용 증빙 서류 모아보기 검색 조건. null인 조건은 거르지 않는다.
 *
 * @param documentType 서류 종류, 정확히 같은 값만 조회
 * @param limit 페이지 크기 (1~100)
 * @param page 0부터 시작하는 페이지 번호
 */
data class SearchEvidenceDocumentsQuery(
    val grade: Int? = null,
    val classNumber: Int? = null,
    val categoryType: CategoryType? = null,
    val documentType: String? = null,
    val scoreStatus: ScoreStatus? = null,
    val limit: Int = 20,
    val page: Int = 0,
)
