package team.incube.gsmc.domain.sheet

import team.incube.gsmc.domain.category.CategoryType

/**
 * 엑셀에 영역별 열로 내보내는 카테고리 유형(열 순서). JLPT·JPT는 TOEIC 행을 공유해 TOEIC 열에 합산되고,
 * TOEIC_ACADEMY는 TOEIC 가산점이라 독립 열이 없다.
 */
val SHEET_CATEGORY_TYPES: List<CategoryType> =
    CategoryType.entries - setOf(CategoryType.JLPT, CategoryType.JPT, CategoryType.TOEIC_ACADEMY)

/**
 * @param categoryScores [SHEET_CATEGORY_TYPES] 순서의 영역별 인정 점수 — 학생 학년에서 집계 제외되는 영역은 null(빈 칸)
 */
data class ScoreSheetRow(
    val grade: Int,
    val classNumber: Int,
    val number: Int,
    val name: String,
    val categoryScores: Map<CategoryType, Int?>,
    val totalScore: Int,
)
