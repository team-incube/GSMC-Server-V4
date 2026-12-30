package team.incube.gsmc.domain.score.service.support

import org.springframework.stereotype.Component
import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.file.port.out.FilePersistencePort
import team.incube.gsmc.domain.score.ScoreFiles
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireSelf

/**
 * 점수에 직접 첨부하는 파일 목록의 검증과 연결 교체를 모아둔 헬퍼입니다.
 * 점수 신청([team.incube.gsmc.domain.score.service.AppendMyScoreWithFileService])과
 * 본인 점수 수정([team.incube.gsmc.domain.score.service.ModifyMyScoreService])이 함께 사용한다.
 */
@Component
class ScoreFileLinkSupport(
    private val filePersistencePort: FilePersistencePort,
    private val memberUtil: MemberUtil,
) {
    /**
     * 연결할 파일 목록을 검증해 파일 ID 오름차순으로 반환한다.
     *
     * [scoreId] 점수에 이미 연결된 파일은 다시 보내도 된다. 사전 검사는 명확한 에러 응답을 위한 것이고,
     * 동시 요청으로 같은 파일을 연결하려는 경쟁은 [FilePersistencePort.linkToScore]의 조건부 UPDATE가 막는다.
     *
     * @param fileIds 연결할 파일 ID 목록
     * @param scoreId 파일을 연결할 점수 ID, 아직 저장되지 않은 점수면 null
     * @throws GsmcException 개수·중복 규칙을 어기면 [ErrorCode.INVALID_SCORE_FILES]
     * @throws GsmcException 파일이 없으면 [ErrorCode.FILE_NOT_FOUND], 본인 파일이 아니면 [ErrorCode.FORBIDDEN]
     * @throws GsmcException 다른 점수나 증빙자료에 연결된 파일이면 [ErrorCode.FILE_ALREADY_LINKED]
     */
    fun resolveFiles(
        fileIds: List<Long>,
        scoreId: Long?,
    ): List<File> {
        ScoreFiles.validate(fileIds)
        val filesById = filePersistencePort.findAllByIdIn(fileIds).associateBy { it.fileId }
        return fileIds
            .map { fileId ->
                val file = filesById[fileId] ?: throw GsmcException(ErrorCode.FILE_NOT_FOUND)
                memberUtil.requireSelf(file.userId)
                val linkedElsewhere = (file.scoreId != null && file.scoreId != scoreId) || file.evidenceId != null
                if (linkedElsewhere) throw GsmcException(ErrorCode.FILE_ALREADY_LINKED)
                file
            }.sortedBy { it.fileId }
    }

    /**
     * [currentFiles] 중 [newFiles]에 없는 파일의 점수 연결을 해제한다. 파일은 삭제하지 않는다.
     * 저장되지 않은 새 점수를 쓰는 신청 흐름에서도 쓸 수 있도록 점수 ID 없이 동작한다.
     */
    fun unlinkRemoved(
        currentFiles: List<File>,
        newFiles: List<File>,
    ) {
        val newIds = newFiles.map { it.fileId }.toSet()
        currentFiles
            .filter { it.fileId !in newIds }
            .forEach { filePersistencePort.unlinkFromScore(it.fileId) }
    }

    /**
     * [newFiles] 중 아직 연결되지 않은 파일을 [scoreId] 점수에 연결하고 표시용 파일명을 갱신한다.
     * 빠진 파일의 연결 해제는 [unlinkRemoved]가 맡는다.
     *
     * @param scoreId 저장된 점수 ID
     * @param currentFiles 지금 점수에 연결된 파일 목록
     * @param newFiles 연결할 파일 목록
     */
    fun linkAdded(
        scoreId: Long,
        currentFiles: List<File>,
        newFiles: List<File>,
    ) {
        val currentIds = currentFiles.map { it.fileId }.toSet()
        newFiles
            .filter { it.fileId !in currentIds }
            .forEach { filePersistencePort.linkToScore(it.fileId, scoreId) }
        filePersistencePort.refreshDisplayNamesByScoreId(scoreId)
    }
}
