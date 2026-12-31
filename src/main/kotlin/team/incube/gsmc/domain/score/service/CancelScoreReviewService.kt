package team.incube.gsmc.domain.score.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.alert.Alert
import team.incube.gsmc.domain.alert.port.out.AlertEventPublisherPort
import team.incube.gsmc.domain.alert.port.out.AlertPersistencePort
import team.incube.gsmc.domain.score.ReviewScoreCommand
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.port.`in`.CancelScoreReviewUseCase
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreTotalCacheInvalidationPort
import team.incube.gsmc.domain.score.service.support.ScoreReviewSupport
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

private val CANCELLABLE_STATUSES = setOf(ScoreStatus.APPROVED, ScoreStatus.REJECTED)

/**
 * 심사 취소 유스케이스 구현 클래스입니다.
 * [CancelScoreReviewUseCase]를 구현하며, 교사(TEACHER) 이상만 호출을 허용합니다. 승인·반려된 점수를 `PENDING`으로
 * 되돌려 다시 심사할 수 있게 한다. 점수 행을 [ScorePersistencePort.findByIdForUpdate]로 잠근 뒤, 교사가 확인한
 * 상태·버전이 최신 값과 다르면 다른 교사의 처리나 학생 수정·재제출로 보고 충돌로 거부한다. 같은 요청을 다시 보내도
 * 상태가 이미 바뀌었으므로 충돌로 거부되어 이중 처리되지 않는다.
 *
 * 현재 반려 사유는 지우지만 과거 반려 사례([team.incube.gsmc.domain.score.ScoreRejection])는 그대로 둔다.
 * 결정 시각([team.incube.gsmc.domain.score.Score.reviewedAt])은 마지막 결정 시각이라 바꾸지 않는다.
 * 승인이었던 비누적 점수를 취소하면 [ScoreReviewSupport.restoreSuperseded]로 이전 승인 점수를 복구한다.
 * 취소마다 감사 이력을 남기고 총점 캐시를 무효화하며, 학생에게 심사 취소 알림을 보낸다.
 */
@Port(direction = PortDirection.INBOUND)
class CancelScoreReviewService(
    private val scorePersistencePort: ScorePersistencePort,
    private val alertPersistencePort: AlertPersistencePort,
    private val alertEventPublisherPort: AlertEventPublisherPort,
    private val scoreTotalCacheInvalidationPort: ScoreTotalCacheInvalidationPort,
    private val memberUtil: MemberUtil,
    private val scoreReviewSupport: ScoreReviewSupport,
) : CancelScoreReviewUseCase {
    @Transactional
    override fun execute(
        scoreId: Long,
        command: ReviewScoreCommand,
    ): Boolean {
        memberUtil.requireTeacherOrAbove()
        val expectedStatus = command.expectedStatus
        if (expectedStatus == null || expectedStatus !in CANCELLABLE_STATUSES) {
            throw GsmcException(ErrorCode.INVALID_SCORE_REVIEW_INPUT)
        }
        val reason = scoreReviewSupport.requireReason(command.reason)

        val score = scorePersistencePort.findByIdForUpdate(scoreId) ?: throw GsmcException(ErrorCode.SCORE_NOT_FOUND)
        scoreReviewSupport.verifyExpectation(score, command, required = true)
        scoreReviewSupport.ensureRevocable(score)

        scorePersistencePort.save(score.copy(scoreStatus = ScoreStatus.PENDING, rejectionReason = null))
        scoreReviewSupport.restoreSuperseded(score)
        scoreReviewSupport.recordHistory(score, ScoreStatus.PENDING, reason)

        scoreTotalCacheInvalidationPort.invalidate(score.userId)
        val savedAlert =
            alertPersistencePort.save(
                Alert.reviewCancelled(
                    userId = score.userId,
                    scoreId = score.scoreId,
                    categoryName = score.category.categoryKoreanName,
                    reason = reason,
                ),
            )
        alertEventPublisherPort.publish(savedAlert)

        return true
    }
}
