@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.member.port.`in`

import team.incube.gsmc.domain.member.Homeroom

/**
 * 현재 로그인한 교사의 담임 학급 조회 유스케이스 인터페이스입니다.
 */
interface FetchMyHomeroomUseCase {
    /**
     * 현재 로그인한 교사의 담임 학급을 조회한다.
     *
     * @return 담임 학급, 아직 입력 화면에서 응답하지 않았으면 null
     */
    fun execute(): Homeroom?
}
