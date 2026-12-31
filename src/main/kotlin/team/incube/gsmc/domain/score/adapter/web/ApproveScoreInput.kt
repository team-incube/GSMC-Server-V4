package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.score.ReviewScoreCommand
import team.incube.gsmc.domain.score.ScoreStatus

data class ApproveScoreInput(
    val expectedStatus: ScoreStatus? = null,
    val expectedVersion: Long? = null,
    val reason: String? = null,
) {
    fun toCommand(): ReviewScoreCommand = ReviewScoreCommand(expectedStatus, expectedVersion, reason)
}
