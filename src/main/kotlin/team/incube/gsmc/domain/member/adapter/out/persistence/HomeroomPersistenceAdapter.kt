package team.incube.gsmc.domain.member.adapter.out.persistence

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.repository.findByIdOrNull
import team.incube.gsmc.domain.member.Homeroom
import team.incube.gsmc.domain.member.adapter.out.persistence.entity.toDomain
import team.incube.gsmc.domain.member.adapter.out.persistence.entity.toEntity
import team.incube.gsmc.domain.member.adapter.out.persistence.repository.HomeroomJpaRepository
import team.incube.gsmc.domain.member.port.out.HomeroomPersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.adapter.Adapter
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException

/**
 * 교사 담임 학급의 조회·저장을 담당하는 아웃바운드 어댑터 클래스입니다. [HomeroomPersistencePort]를 구현합니다.
 */
@Adapter(direction = PortDirection.OUTBOUND)
class HomeroomPersistenceAdapter(
    private val homeroomJpaRepository: HomeroomJpaRepository,
) : HomeroomPersistencePort {
    override fun findByUserId(userId: Long): Homeroom? = homeroomJpaRepository.findByIdOrNull(userId)?.toDomain()

    override fun findByGradeAndClassNumber(
        grade: Int,
        classNumber: Int,
    ): Homeroom? = homeroomJpaRepository.findByGradeAndClassNumber(grade, classNumber)?.toDomain()

    /**
     * 서비스의 사전 확인과 저장 사이에 다른 교사가 같은 학급을 먼저 등록하면 유니크 제약 위반이 발생하므로,
     * 이를 [ErrorCode.HOMEROOM_ALREADY_ASSIGNED]로 변환한다.
     */
    override fun save(homeroom: Homeroom): Homeroom =
        try {
            homeroomJpaRepository.saveAndFlush(homeroom.toEntity()).toDomain()
        } catch (e: DataIntegrityViolationException) {
            if (e.mostSpecificCause.message?.contains(GRADE_CLASS_UNIQUE_CONSTRAINT) == true) {
                throw GsmcException(ErrorCode.HOMEROOM_ALREADY_ASSIGNED)
            }
            throw e
        }

    private companion object {
        const val GRADE_CLASS_UNIQUE_CONSTRAINT = "uk_homeroom_grade_class_number"
    }
}
