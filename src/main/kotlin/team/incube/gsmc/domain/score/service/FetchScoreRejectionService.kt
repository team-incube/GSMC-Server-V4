package team.incube.gsmc.domain.score.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.file.port.out.FilePersistencePort
import team.incube.gsmc.domain.member.port.out.MemberPersistencePort
import team.incube.gsmc.domain.score.ScoreRejectionDetail
import team.incube.gsmc.domain.score.port.`in`.FetchScoreRejectionUseCase
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreRejectionPersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

/**
 * 교사용 반려 사례 상세 조회 유스케이스 구현 클래스입니다.
 * 교사 이상 권한만 호출할 수 있다. 반려 당시 스냅샷의 파일은 지금도 남아 있는지 확인해 남은 파일만 함께 돌려주고,
 * 원본 점수와 학생 정보는 현재 상태로 따로 조회해 당시 기록과 섞이지 않게 한다.
 */
@Port(direction = PortDirection.INBOUND)
class FetchScoreRejectionService(
    private val scoreRejectionPersistencePort: ScoreRejectionPersistencePort,
    private val scorePersistencePort: ScorePersistencePort,
    private val filePersistencePort: FilePersistencePort,
    private val memberPersistencePort: MemberPersistencePort,
    private val memberUtil: MemberUtil,
) : FetchScoreRejectionUseCase {
    /**
     * @throws GsmcException 교사 이상이 아니면 [ErrorCode.FORBIDDEN], 반려 사례가 없으면 [ErrorCode.SCORE_REJECTION_NOT_FOUND]
     */
    @Transactional(readOnly = true)
    override fun execute(rejectionId: Long): ScoreRejectionDetail {
        memberUtil.requireTeacherOrAbove()
        val rejection =
            scoreRejectionPersistencePort.findById(rejectionId)
                ?: throw GsmcException(ErrorCode.SCORE_REJECTION_NOT_FOUND)

        val snapshotFiles = rejection.snapshot?.files.orEmpty()
        val existingFiles =
            if (snapshotFiles.isEmpty()) {
                emptyMap()
            } else {
                filePersistencePort.findAllByIdIn(snapshotFiles.map { it.fileId }).associateBy { it.fileId }
            }
        val currentScore = rejection.scoreId?.let { scorePersistencePort.findById(it) }

        return ScoreRejectionDetail(
            rejection = rejection,
            files = snapshotFiles.map { it to existingFiles[it.fileId] },
            currentScore = currentScore,
            student = currentScore?.let { memberPersistencePort.findByMemberId(it.userId) },
        )
    }
}
