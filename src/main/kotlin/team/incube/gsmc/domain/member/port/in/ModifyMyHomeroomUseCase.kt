@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.member.port.`in`

import team.incube.gsmc.domain.member.Homeroom

/**
 * 현재 로그인한 교사의 담임 학급 등록·수정 유스케이스 인터페이스입니다.
 */
interface ModifyMyHomeroomUseCase {
    /**
     * 현재 로그인한 교사의 담임 학급을 저장한다. 학년과 반이 모두 null이면 담임이 아닌 것으로 저장한다.
     *
     * @param grade 담임 학년 (1~3), 담임이 아니면 null
     * @param classNumber 담임 반 (1~4), 담임이 아니면 null
     * @return 저장된 담임 학급
     */
    fun execute(
        grade: Int?,
        classNumber: Int?,
    ): Homeroom
}
