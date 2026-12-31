package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.score.ReviewScoreCommand
import team.incube.gsmc.domain.score.ScoreStatus

data class RejectScoreInput(
    val rejectionReason: String,
    val expectedStatus: ScoreStatus? = null,
    val expectedVersion: Long? = null,
) {
    fun toCommand(): ReviewScoreCommand = ReviewScoreCommand(expectedStatus, expectedVersion)
}
