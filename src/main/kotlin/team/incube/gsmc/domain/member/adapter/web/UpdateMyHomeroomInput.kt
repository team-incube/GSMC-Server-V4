package team.incube.gsmc.domain.member.adapter.web

/**
 * 교사 담임 학급 저장 GraphQL 입력 DTO입니다. 학년과 반을 모두 비우면 담임이 아닌 것으로 저장합니다.
 *
 * @param grade 담임 학년 (1~3)
 * @param classNumber 담임 반 (1~4)
 */
data class UpdateMyHomeroomInput(
    val grade: Int? = null,
    val classNumber: Int? = null,
)
