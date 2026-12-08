package team.incube.gsmc.domain.member.adapter.out.persistence.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

/**
 * 교사 담임 학급 엔티티
 *
 * 교사 한 명당 한 행을 가지며, 한 학급(학년·반)에는 담임이 한 명만 등록될 수 있다.
 * 담임이 아닌 교사는 학년·반이 모두 null이다.
 */
@Entity
@Table(
    name = "homeroom_tb",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_homeroom_grade_class_number",
            columnNames = ["grade", "class_number"],
        ),
    ],
)
class HomeroomJpaEntity(
    /** 교사 사용자 식별자 */
    @Id
    @Column(name = "user_id", nullable = false)
    val userId: Long,
    /** 담임 학년 (1~3) */
    @Column(name = "grade", nullable = true)
    val grade: Int?,
    /** 담임 반 (1~4) */
    @Column(name = "class_number", nullable = true)
    val classNumber: Int?,
)
