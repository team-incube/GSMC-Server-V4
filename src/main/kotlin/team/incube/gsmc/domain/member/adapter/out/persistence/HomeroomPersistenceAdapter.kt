package team.incube.gsmc.domain.member.adapter.out.persistence

import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.repository.findByIdOrNull
import team.incube.gsmc.domain.member.Homeroom
import team.incube.gsmc.domain.member.adapter.out.persistence.entity.toDomain
import team.incube.gsmc.domain.member.adapter.out.persistence.entity.toEntity
import team.incube.gsmc.domain.member.adapter.out.persistence.repository.HomeroomJpaRepository
import team.incube.gsmc.domain.member.port.out.HomeroomPersistencePort
import team.incube.gsmc.domain.user.adapter.out.persistence.entity.UserJpaEntity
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
    private val entityManager: EntityManager,
) : HomeroomPersistencePort {
    /**
     * 담임 학급 행은 첫 저장 전에는 없어서 잠글 수 없으므로, 항상 존재하는 `user_tb` 행을 잠근다.
     * 같은 교사의 동시 첫 저장이 모두 신규 행으로 판단해 기본 키 충돌을 내는 것을 막는다.
     */
    override fun lockByUserId(userId: Long) {
        entityManager.find(UserJpaEntity::class.java, userId, LockModeType.PESSIMISTIC_WRITE)
    }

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
