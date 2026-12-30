package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.score.AwardCompetitionType
import team.incube.gsmc.domain.score.ScoreFiles
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import java.time.LocalDate

data class ScoreWithValueAndFileInput(
    val value: String?,
    val fileId: Long? = null,
    val fileIds: List<Long>? = null,
    val activityDate: LocalDate? = null,
    val competitionType: AwardCompetitionType? = null,
) {
    /**
     * 단일 파일 입력(`fileId`)과 목록 입력(`fileIds`)을 하나의 목록으로 합친다.
     *
     * @throws GsmcException 둘 다 없거나 함께 보내면 [ErrorCode.INVALID_SCORE_FILES]
     */
    fun resolveFileIds(): List<Long> =
        ScoreFiles.merge(fileId, fileIds) ?: throw GsmcException(ErrorCode.INVALID_SCORE_FILES)
}
