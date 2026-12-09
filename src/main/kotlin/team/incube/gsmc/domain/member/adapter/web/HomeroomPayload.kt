package team.incube.gsmc.domain.member.adapter.web

import team.incube.gsmc.domain.member.Homeroom

/**
 * 교사 담임 학급 GraphQL 응답 DTO입니다.
 *
 * @param answered 담임 학급 입력 화면에서 응답했는지 여부. false면 아직 응답하지 않았다.
 * @param grade 담임 학년, 담임이 아니거나 응답하지 않았으면 null
 * @param classNumber 담임 반, 담임이 아니거나 응답하지 않았으면 null
 */
data class HomeroomPayload(
    val answered: Boolean,
    val grade: Int?,
    val classNumber: Int?,
) {
    companion object {
        /** 아직 담임 학급 입력 화면에서 응답하지 않은 교사의 응답 */
        val NOT_ANSWERED = HomeroomPayload(answered = false, grade = null, classNumber = null)
    }
}

/**
 * 도메인 모델 [Homeroom]을 [HomeroomPayload]로 변환한다. null이면 아직 응답하지 않은 것으로 본다.
 */
fun Homeroom?.toPayload(): HomeroomPayload =
    this?.let { HomeroomPayload(answered = true, grade = it.grade, classNumber = it.classNumber) }
        ?: HomeroomPayload.NOT_ANSWERED
