package team.incube.gsmc.domain.score.adapter.out.persistence.entity

import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.ScoreRejectionSnapshot

fun ScoreRejectionJpaEntity.toDomain(snapshot: ScoreRejectionSnapshot?): ScoreRejection =
    ScoreRejection(
        rejectionId = rejectionId,
        scoreId = scoreId,
        categoryType = categoryType,
        categoryKoreanName = categoryKoreanName,
        activityName = activityName,
        rejectionReason = rejectionReason,
        rejectedAt = rejectedAt,
        snapshot = snapshot,
    )

fun ScoreRejection.toEntity(snapshotJson: String?): ScoreRejectionJpaEntity =
    ScoreRejectionJpaEntity(
        rejectionId = rejectionId,
        scoreId = scoreId,
        categoryType = categoryType,
        categoryKoreanName = categoryKoreanName,
        activityName = activityName,
        rejectionReason = rejectionReason,
        rejectedAt = rejectedAt,
        snapshot = snapshotJson,
    )
