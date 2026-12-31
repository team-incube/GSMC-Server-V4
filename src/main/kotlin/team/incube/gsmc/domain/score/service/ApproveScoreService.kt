package team.incube.gsmc.domain.score.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.alert.Alert
import team.incube.gsmc.domain.alert.port.out.AlertEventPublisherPort
import team.incube.gsmc.domain.alert.port.out.AlertPersistencePort
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.port.`in`.ApproveScoreUseCase
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreTotalCacheInvalidationPort
import team.incube.gsmc.domain.score.service.support.ScoreReviewSupport
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

/**
 * 점수 승인 유스케이스 구현 클래스입니다.
 * [ApproveScoreUseCase]를 구현하며, 교사(TEACHER) 이상만 호출을 허용합니다. 상태 전이 유효성은
 * 검증하지 않고 무조건 `APPROVED`로 갈아끼웁니다. 조회는 [ScorePersistencePort.findByIdForUpdate]로
 * 비관적 쓰기 락을 걸어, 같은 점수에 대한 동시 승인/거절 요청이 서로의 조회~저장 사이에 끼어들어
 * lost update를 일으키지 않도록 한다. 이미 `APPROVED`인 점수를 다시 승인하는 경우는 락을 잡은 직후
 * early return으로 끝내 save·정리·알림·캐시 무효화를 전부 스킵한다. 비누적 카테고리에서 밀려나는 기존 승인
 * 점수는 지우지 않고 [ScoreReviewSupport.supersedeApproved]로 보존해, 이번 승인이 취소·반려되면 복구할 수 있게 한다.
 * 알림 저장 직후 [AlertEventPublisherPort]로 SSE 실시간 전달을 요청하지만, 실제 전송은 이 트랜잭션이
 * Commit된 이후에만 이뤄진다.
 */
@Port(direction = PortDirection.INBOUND)
class ApproveScoreService(
    private val scorePersistencePort: ScorePersistencePort,
    private val alertPersistencePort: AlertPersistencePort,
    private val alertEventPublisherPort: AlertEventPublisherPort,
    private val scoreTotalCacheInvalidationPort: ScoreTotalCacheInvalidationPort,
    private val memberUtil: MemberUtil,
    private val scoreReviewSupport: ScoreReviewSupport,
) : ApproveScoreUseCase {
    @Transactional
    override fun execute(scoreId: Long): Boolean {
        memberUtil.requireTeacherOrAbove()

        val score = scorePersistencePort.findByIdForUpdate(scoreId) ?: throw GsmcException(ErrorCode.SCORE_NOT_FOUND)
        if (score.scoreStatus == ScoreStatus.APPROVED) return true

        scoreReviewSupport.supersedeApproved(score)
        scorePersistencePort.save(score.copy(scoreStatus = ScoreStatus.APPROVED, rejectionReason = null))

        scoreTotalCacheInvalidationPort.invalidate(score.userId)
        val savedAlert =
            alertPersistencePort.save(
                Alert.approved(
                    userId = score.userId,
                    scoreId = score.scoreId,
                    categoryName = score.category.categoryKoreanName,
                ),
            )
        alertEventPublisherPort.publish(savedAlert)

        return true
    }
}
