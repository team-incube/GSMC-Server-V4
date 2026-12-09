package team.incube.gsmc.domain.member.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.member.Homeroom
import team.incube.gsmc.domain.member.port.`in`.FetchMyHomeroomUseCase
import team.incube.gsmc.domain.member.port.out.HomeroomPersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

/**
 * 현재 로그인한 교사의 담임 학급 조회 유스케이스 구현 클래스입니다.
 * 교사 이상 권한만 호출할 수 있습니다.
 */
@Port(direction = PortDirection.INBOUND)
class FetchMyHomeroomService(
    private val homeroomPersistencePort: HomeroomPersistencePort,
    private val memberUtil: MemberUtil,
) : FetchMyHomeroomUseCase {
    @Transactional(readOnly = true)
    override fun execute(): Homeroom? {
        memberUtil.requireTeacherOrAbove()
        return homeroomPersistencePort.findByUserId(memberUtil.getCurrentUserId())
    }
}
