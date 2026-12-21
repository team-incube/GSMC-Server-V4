package team.incube.gsmc.domain.user.adapter.out.persistence.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import jakarta.validation.constraints.Pattern
import team.incube.gsmc.domain.user.UserRole

/**
 * 사용자 정보 엔티티
 *
 * 학교 구성원(학생/교사)의 기본 정보를 저장한다.
 * 학년·반·번호 조합으로 학생을 고유하게 식별할 수 있다.
 * 이메일은 gsm.hs.kr 도메인만 허용한다.
 *
 * @see UserRole
 */
@Entity
@Table(
    name = "user_tb",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_user_grade_class_number",
            columnNames = ["user_grade", "user_class_number", "user_number"],
        ),
    ],
)
class UserJpaEntity(
    /** 사용자 고유 식별자 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id", nullable = false)
    val userId: Long = 0,
    /** 사용자 이름. 교사는 DataGSM이 이름을 내려주지 않는 드문 경우 이메일로 대체되므로 user_email과 길이를 맞춘다 */
    @Column(name = "user_name", nullable = false, length = 100)
    val userName: String,
    /** 학교 이메일 — gsm.hs.kr 도메인만 허용, 중복 불가 */
    @field:Pattern(
        regexp = "^[\\w.+\\-]+@gsm\\.hs\\.kr$",
        message = "이메일은 gsm.hs.kr 도메인만 허용됩니다.",
    )
    @Column(name = "user_email", nullable = false, unique = true, length = 100)
    val userEmail: String,
    /** 학년 (1~3) */
    @Column(name = "user_grade", nullable = true)
    val userGrade: Int?,
    /** 반 번호 */
    @Column(name = "user_class_number", nullable = true)
    val userClassNumber: Int?,
    /** 번호 */
    @Column(name = "user_number", nullable = true)
    val userNumber: Int?,
    /** 권한 역할 — DataGSM OAuth 로그인 시 isStudent 값에 따라 [UserRole.STUDENT] 또는 [UserRole.TEACHER]로 즉시 할당 */
    @Enumerated(EnumType.STRING)
    @Column(name = "user_role", nullable = false, length = 50)
    val userRole: UserRole,
)
