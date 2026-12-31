package team.incube.gsmc.domain.score.service.support

import org.springframework.stereotype.Component
import team.incube.gsmc.domain.score.ReviewScoreCommand
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreReviewHistory
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreReviewHistoryPersistencePort
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDateTime

private const val MAX_REVIEW_REASON_LENGTH = 500

/**
 * 승인·반려·심사 취소 서비스가 함께 쓰는 심사 공통 처리입니다. 트랜잭션은 호출한 서비스의 것을 그대로 쓴다.
 *
 * 비누적 카테고리는 인정 점수가 언제나 최대 1건이다. 새 점수가 승인되면 기존 승인 점수를 지우지 않고
 * [ScoreStatus.SUPERSEDED]로 바꿔 증빙·파일과 함께 보존하고, 새 승인이 취소·반려되면 가장 최근에 밀려난
 * 점수를 다시 승인 상태로 되돌린다. A→B→C 순으로 승인됐다면 C를 취소하면 B가, 이어서 B를 취소하면 A가 복구된다.
 *
 * 이미 결정된 점수의 취소·정정은 교사가 화면에서 확인한 상태·버전이 잠금 후 최신 값과 같을 때만 허용하고,
 * 처리마다 [ScoreReviewHistory]를 남긴다.
 */
@Component
class ScoreReviewSupport(
    private val scorePersistencePort: ScorePersistencePort,
    private val scoreReviewHistoryPersistencePort: ScoreReviewHistoryPersistencePort,
    private val memberUtil: MemberUtil,
) {
    /**
     * 잠근 [score]가 교사가 확인한 상태·버전과 같은지 검증한다. [required]가 false(첫 심사)면 값이 온 것만 비교한다.
     *
     * @throws GsmcException 대체된 점수면 [ErrorCode.SCORE_NOT_REVIEWABLE]
     * @throws GsmcException [required]인데 기대 상태·버전이 없으면 [ErrorCode.INVALID_SCORE_REVIEW_INPUT]
     * @throws GsmcException 기대 상태·버전이 다르면 [ErrorCode.SCORE_REVIEW_CONFLICT]
     */
    fun verifyExpectation(
        score: Score,
        command: ReviewScoreCommand,
        required: Boolean,
    ) {
        if (score.scoreStatus == ScoreStatus.SUPERSEDED) throw GsmcException(ErrorCode.SCORE_NOT_REVIEWABLE)
        if (required && (command.expectedStatus == null || command.expectedVersion == null)) {
            throw GsmcException(ErrorCode.INVALID_SCORE_REVIEW_INPUT)
        }
        val statusChanged = command.expectedStatus != null && command.expectedStatus != score.scoreStatus
        val versionChanged = command.expectedVersion != null && command.expectedVersion != score.version
        if (statusChanged || versionChanged) throw GsmcException(ErrorCode.SCORE_REVIEW_CONFLICT)
    }

    /**
     * 취소·정정 사유를 검증해 돌려준다.
     *
     * @throws GsmcException 비었거나 500자를 넘으면 [ErrorCode.INVALID_SCORE_REVIEW_INPUT]
     */
    fun requireReason(reason: String?): String {
        if (reason.isNullOrBlank() || reason.length > MAX_REVIEW_REASON_LENGTH) {
            throw GsmcException(ErrorCode.INVALID_SCORE_REVIEW_INPUT)
        }
        return reason
    }

    /** 처리 전 [before]에서 [toStatus]로 바뀐 취소·정정 이력을 현재 교사를 처리자로 남긴다. */
    fun recordHistory(
        before: Score,
        toStatus: ScoreStatus,
        reason: String,
    ) {
        scoreReviewHistoryPersistencePort.save(
            ScoreReviewHistory(
                historyId = 0,
                scoreId = before.scoreId,
                fromStatus = before.scoreStatus,
                toStatus = toStatus,
                actorId = memberUtil.getCurrentUserId(),
                reason = reason,
                submissionVersion = before.version,
                createdAt = LocalDateTime.now(),
            ),
        )
    }

    /** [approving]이 승인되면서 밀려나는 기존 승인 점수를 [ScoreStatus.SUPERSEDED]로 바꾼다. 누적 카테고리는 대상이 아니다. */
    fun supersedeApproved(approving: Score) {
        if (approving.category.isAccumulated) return
        val approved =
            scorePersistencePort
                .findApprovedByUserIdAndCategoryType(approving.userId, approving.category.categoryType)
                ?.takeIf { it.scoreId != approving.scoreId } ?: return
        scorePersistencePort.save(
            approved.copy(scoreStatus = ScoreStatus.SUPERSEDED, supersededAt = LocalDateTime.now()),
        )
    }

    /**
     * 승인된 비누적 점수 [score]를 승인 외 상태로 되돌릴 수 있는지 확인한다. 비누적 카테고리는 미승인 신청을 1건만
     * 가질 수 있으므로, 같은 카테고리에 심사 중이거나 반려된 다른 신청이 있으면 되돌릴 수 없다.
     *
     * @throws GsmcException 다른 미승인 신청이 있으면 [ErrorCode.SCORE_UNAPPROVED_SUBMISSION_EXISTS]
     */
    fun ensureRevocable(score: Score) {
        if (score.category.isAccumulated || score.scoreStatus != ScoreStatus.APPROVED) return
        val unapproved =
            scorePersistencePort.findUnapprovedByUserIdAndCategoryType(score.userId, score.category.categoryType)
        if (unapproved != null) throw GsmcException(ErrorCode.SCORE_UNAPPROVED_SUBMISSION_EXISTS)
    }

    /**
     * 승인이었던 [revoked]가 취소·반려되어 빈 승인 자리에 가장 최근에 밀려난 점수를 되돌린다.
     * [revoked]를 저장한 뒤에 호출해야 하며, 다른 승인 점수가 이미 자리를 차지하고 있으면 아무것도 하지 않는다.
     */
    fun restoreSuperseded(revoked: Score) {
        if (revoked.category.isAccumulated || revoked.scoreStatus != ScoreStatus.APPROVED) return
        val userId = revoked.userId
        val categoryType = revoked.category.categoryType
        if (scorePersistencePort.findApprovedByUserIdAndCategoryType(userId, categoryType) != null) return
        val superseded =
            scorePersistencePort.findLatestSupersededByUserIdAndCategoryType(userId, categoryType) ?: return
        scorePersistencePort.save(superseded.copy(scoreStatus = ScoreStatus.APPROVED, supersededAt = null))
    }
}
