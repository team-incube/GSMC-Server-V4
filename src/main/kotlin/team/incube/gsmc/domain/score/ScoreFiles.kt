package team.incube.gsmc.domain.score

import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException

/**
 * 점수에 직접 첨부하는 증빙 파일 목록의 입력 규칙입니다.
 *
 * 증빙 방식이 FILE인 카테고리는 점수 하나에 파일을 최대 [MAX_COUNT]개까지 첨부할 수 있다.
 * 파일을 하나만 받던 기존 입력(`fileId`)과 목록 입력(`fileIds`)을 함께 받는 동안에는 [merge]로 하나로 합친다.
 */
object ScoreFiles {
    /** 점수 하나에 첨부할 수 있는 최대 파일 수 */
    const val MAX_COUNT = 5

    /**
     * 단일 파일 입력과 목록 입력을 하나의 목록으로 합친다. 둘 다 없으면 null을 반환한다.
     *
     * @throws GsmcException 둘을 함께 보내면 [ErrorCode.INVALID_SCORE_FILES]
     */
    fun merge(
        fileId: Long?,
        fileIds: List<Long>?,
    ): List<Long>? {
        if (fileId != null && fileIds != null) throw GsmcException(ErrorCode.INVALID_SCORE_FILES)
        return fileIds ?: fileId?.let { listOf(it) }
    }

    /**
     * 파일 목록이 비어 있지 않고, [MAX_COUNT]개 이하이며, 중복이 없는지 확인한다.
     *
     * @throws GsmcException 규칙을 어기면 [ErrorCode.INVALID_SCORE_FILES]
     */
    fun validate(fileIds: List<Long>) {
        if (fileIds.isEmpty() || fileIds.size > MAX_COUNT || fileIds.toSet().size != fileIds.size) {
            throw GsmcException(ErrorCode.INVALID_SCORE_FILES)
        }
    }
}
