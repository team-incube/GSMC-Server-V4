package team.incube.gsmc.domain.member.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.member.Homeroom
import team.incube.gsmc.domain.member.port.`in`.ModifyMyHomeroomUseCase
import team.incube.gsmc.domain.member.port.out.HomeroomPersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

/**
 * 현재 로그인한 교사의 담임 학급 등록·수정 유스케이스 구현 클래스입니다.
 * 교사 이상 권한만 호출할 수 있고, 한 학급에는 담임을 한 명만 등록할 수 있습니다.
 * 학년과 반을 모두 비우면 담임이 아닌 것으로 저장합니다(입력을 건너뛴 경우 포함).
 */
@Port(direction = PortDirection.INBOUND)
class ModifyMyHomeroomService(
    private val homeroomPersistencePort: HomeroomPersistencePort,
    private val memberUtil: MemberUtil,
) : ModifyMyHomeroomUseCase {
    /**
     * @throws GsmcException 교사 이상이 아니면 [ErrorCode.FORBIDDEN], 학년·반 중 하나만 입력하면
     * [ErrorCode.INVALID_HOMEROOM], 범위를 벗어나면 [ErrorCode.INVALID_GRADE]·[ErrorCode.INVALID_CLASS_NUMBER],
     * 다른 교사가 이미 담임이면 [ErrorCode.HOMEROOM_ALREADY_ASSIGNED]
     */
    @Transactional
    override fun execute(
        grade: Int?,
        classNumber: Int?,
    ): Homeroom {
        memberUtil.requireTeacherOrAbove()
        val userId = memberUtil.getCurrentUserId()

        if ((grade == null) != (classNumber == null)) throw GsmcException(ErrorCode.INVALID_HOMEROOM)
        if (grade != null && grade !in GRADE_RANGE) throw GsmcException(ErrorCode.INVALID_GRADE)
        if (classNumber != null && classNumber !in CLASS_NUMBER_RANGE) {
            throw GsmcException(ErrorCode.INVALID_CLASS_NUMBER)
        }

        // 같은 교사의 중복 요청이 동시에 첫 저장을 시도하면 기본 키 충돌이 나므로 교사 단위로 직렬화한다.
        homeroomPersistencePort.lockByUserId(userId)
        if (grade != null && classNumber != null) {
            val current = homeroomPersistencePort.findByGradeAndClassNumber(grade, classNumber)
            if (current != null && current.userId != userId) {
                throw GsmcException(ErrorCode.HOMEROOM_ALREADY_ASSIGNED)
            }
        }

        return homeroomPersistencePort.save(Homeroom(userId, grade, classNumber))
    }

    private companion object {
        val GRADE_RANGE = 1..3
        val CLASS_NUMBER_RANGE = 1..4
    }
}
