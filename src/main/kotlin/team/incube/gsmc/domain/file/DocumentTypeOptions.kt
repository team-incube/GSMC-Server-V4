package team.incube.gsmc.domain.file

import team.incube.gsmc.domain.category.CategoryType

/**
 * 카테고리별 증빙 서류 종류 선택지. 학생은 이 중에서 고르거나, 맞는 것이 없으면 직접 입력한다.
 *
 * 초안 목록이다. 운영 중 선택지를 바꿔도 이미 저장된 파일의 서류 종류와 표시용 파일명은 바뀌지 않는다.
 */
object DocumentTypeOptions {
    const val MAX_LENGTH = 50

    private val SCORE_REPORT = listOf("성적표", "성적 확인서")

    private val OPTIONS: Map<CategoryType, List<String>> =
        mapOf(
            CategoryType.CERTIFICATE to listOf("자격증 사본", "합격 확인서"),
            CategoryType.TOPCIT to SCORE_REPORT,
            CategoryType.TOEIC to SCORE_REPORT,
            CategoryType.JLPT to SCORE_REPORT,
            CategoryType.JPT to SCORE_REPORT,
            CategoryType.TOEIC_ACADEMY to listOf("수강 확인서", "출석 확인서"),
            CategoryType.READ_A_THON to listOf("독서 인증서", "독서 기록"),
            CategoryType.VOLUNTEER to listOf("봉사활동 확인서"),
            CategoryType.PROJECT_PARTICIPATION to listOf("참여 확인서", "결과물"),
            CategoryType.AWARD to listOf("상장", "수상 확인서"),
            CategoryType.ACADEMIC_GRADE to SCORE_REPORT,
            CategoryType.EXTERNAL_ACTIVITY to listOf("참여 확인서", "수료증"),
            CategoryType.NCS to SCORE_REPORT,
            CategoryType.NEWRROW_SCHOOL to listOf("참여 확인서", "수료증"),
        )

    fun of(categoryType: CategoryType): List<String> = OPTIONS[categoryType].orEmpty()
}
