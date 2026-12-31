package team.incube.gsmc.domain.score.adapter.out.persistence.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import team.incube.gsmc.domain.category.CategoryType
import java.time.LocalDateTime

/**
 * 점수 반려 사례 엔티티
 *
 * 반려될 때마다 한 행을 남기며, 원본 점수가 재제출·삭제되어도 유지된다. 학생 식별 정보는 저장하지 않는다.
 * 원본 점수가 삭제되어도 남아야 하므로 [scoreId]는 FK 없이 값만 보관한다.
 */
@Entity
@Table(
    name = "score_rejection_tb",
    indexes = [
        Index(name = "idx_score_rejection_rejected_at", columnList = "rejected_at"),
        Index(name = "idx_score_rejection_category_type_rejected_at", columnList = "category_type, rejected_at"),
        Index(name = "idx_score_rejection_score_id", columnList = "score_id"),
    ],
)
class ScoreRejectionJpaEntity(
    /** 반려 사례 식별자 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rejection_id", nullable = false)
    val rejectionId: Long = 0,
    /** 원본 점수 식별자 (추적용, FK 없음) */
    @Column(name = "score_id", nullable = true)
    val scoreId: Long?,
    /** 표시용 카테고리 유형 */
    @Enumerated(EnumType.STRING)
    @Column(name = "category_type", nullable = false, length = 30)
    val categoryType: CategoryType,
    /** 표시용 카테고리 한글명 */
    @Column(name = "category_korean_name", nullable = false, length = 50)
    val categoryKoreanName: String,
    /** 활동명 */
    @Column(name = "activity_name", nullable = true, length = 255)
    val activityName: String?,
    /** 반려 사유 */
    @Column(name = "rejection_reason", nullable = false, length = 500)
    var rejectionReason: String,
    /** 반려 일시 */
    @Column(name = "rejected_at", nullable = false)
    val rejectedAt: LocalDateTime,
    /** 반려 시점 제출 내용 스냅샷(JSON), 스냅샷 저장 전 사례는 null */
    @Column(name = "snapshot", nullable = true, columnDefinition = "MEDIUMTEXT")
    val snapshot: String?,
)
