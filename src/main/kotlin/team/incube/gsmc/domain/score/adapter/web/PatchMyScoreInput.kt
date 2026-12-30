package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.score.AwardCompetitionType
import team.incube.gsmc.domain.score.ModifyMyScoreCommand
import team.incube.gsmc.domain.score.ScoreFiles
import java.time.LocalDate

data class PatchMyScoreInput(
    val value: String? = null,
    val fileId: Long? = null,
    val fileIds: List<Long>? = null,
    val activityDate: LocalDate? = null,
    val competitionType: AwardCompetitionType? = null,
) {
    fun toCommand(): ModifyMyScoreCommand =
        ModifyMyScoreCommand(value, ScoreFiles.merge(fileId, fileIds), activityDate, competitionType)
}
