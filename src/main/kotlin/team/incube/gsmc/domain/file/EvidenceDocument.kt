package team.incube.gsmc.domain.file

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreStatus

/**
 * 점수에 제출된 증빙 파일 한 건. 교사용 서류 모아보기에서 파일과 제출 학생·점수 정보를 함께 보여준다.
 *
 * @param file 제출된 파일
 * @param scoreId 파일이 제출된 점수 ID (증빙자료를 통해 제출했으면 그 증빙자료의 점수)
 * @param scoreStatus 점수 상태
 * @param categoryType 카테고리 유형, JLPT·JPT는 신청한 시험 종류
 * @param categoryKoreanName 카테고리 한글명, JLPT·JPT는 시험 이름
 * @param memberId 제출한 학생 ID
 * @param name 제출한 학생 이름
 */
data class EvidenceDocument(
    val file: File,
    val scoreId: Long,
    val scoreStatus: ScoreStatus,
    val categoryType: CategoryType,
    val categoryKoreanName: String,
    val memberId: Long,
    val name: String,
    val grade: Int?,
    val classNumber: Int?,
    val number: Int?,
)
