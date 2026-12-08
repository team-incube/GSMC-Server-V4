package team.incube.gsmc.domain.member

/**
 * 교사의 담임 학급 도메인 모델
 *
 * 교사가 담임 학급 입력 화면에서 응답하면 생성된다. 담임이 아니거나 입력을 건너뛴 교사는
 * [grade]와 [classNumber]가 모두 null이다.
 *
 * @param userId 교사 사용자 식별자
 * @param grade 담임 학년 (1~3), 담임이 아니면 null
 * @param classNumber 담임 반 (1~4), 담임이 아니면 null
 */
data class Homeroom(
    val userId: Long,
    val grade: Int?,
    val classNumber: Int?,
)
