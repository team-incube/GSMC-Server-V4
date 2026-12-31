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
import team.incube.gsmc.domain.score.ScoreStatus
import java.time.LocalDateTime

/**
 * 심사 취소·정정 감사 이력 엔티티
 *
 * 원본 점수가 삭제되어도 남아야 하므로 [scoreId]와 [actorId]는 FK 없이 값만 보관한다.
 */
@Entity
@Table(
    name = "score_review_history_tb",
    indexes = [Index(name = "idx_score_review_history_score_id", columnList = "score_id")],
)
class ScoreReviewHistoryJpaEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id", nullable = false)
    val historyId: Long = 0,
    @Column(name = "score_id", nullable = false)
    val scoreId: Long,
    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", nullable = false, length = 20)
    val fromStatus: ScoreStatus,
    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 20)
    val toStatus: ScoreStatus,
    @Column(name = "actor_id", nullable = false)
    val actorId: Long,
    @Column(name = "reason", nullable = false, length = 500)
    val reason: String,
    @Column(name = "submission_version", nullable = false)
    val submissionVersion: Long,
    @Column(name = "created_at", nullable = false)
    val createdAt: LocalDateTime,
)
