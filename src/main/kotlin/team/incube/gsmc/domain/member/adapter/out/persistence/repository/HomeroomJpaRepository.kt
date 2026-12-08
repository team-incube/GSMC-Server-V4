package team.incube.gsmc.domain.member.adapter.out.persistence.repository

import org.springframework.data.jpa.repository.JpaRepository
import team.incube.gsmc.domain.member.adapter.out.persistence.entity.HomeroomJpaEntity

/**
 * 교사 담임 학급에 대한 JPA 기반 저장소 인터페이스입니다.
 */
interface HomeroomJpaRepository : JpaRepository<HomeroomJpaEntity, Long> {
    fun findByGradeAndClassNumber(
        grade: Int,
        classNumber: Int,
    ): HomeroomJpaEntity?
}
