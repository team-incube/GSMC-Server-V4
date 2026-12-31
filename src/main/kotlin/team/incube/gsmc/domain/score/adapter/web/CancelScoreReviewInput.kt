package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.score.ReviewScoreCommand
import team.incube.gsmc.domain.score.ScoreStatus

data class CancelScoreReviewInput(
    val expectedStatus: ScoreStatus,
    val expectedVersion: Long,
    val reason: String,
) {
    fun toCommand(): ReviewScoreCommand = ReviewScoreCommand(expectedStatus, expectedVersion, reason)
}
