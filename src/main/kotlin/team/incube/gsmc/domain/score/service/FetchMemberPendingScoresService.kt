package team.incube.gsmc.domain.score.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.score.MemberPendingScore
import team.incube.gsmc.domain.score.port.`in`.FetchMemberPendingScoresUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchTotalScoresUseCase.Companion.MAX_MEMBER_IDS
import team.incube.gsmc.domain.score.port.out.MemberPersistencePort
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

@Port(direction = PortDirection.INBOUND)
class FetchMemberPendingScoresService(
    private val scorePersistencePort: ScorePersistencePort,
    private val memberPersistencePort: MemberPersistencePort,
    private val memberUtil: MemberUtil,
) : FetchMemberPendingScoresUseCase {
    @Transactional(readOnly = true)
    override fun execute(memberIds: List<Long>): List<MemberPendingScore> {
        memberUtil.requireTeacherOrAbove()
        val ids = memberIds.distinct()
        if (ids.isEmpty() || ids.size > MAX_MEMBER_IDS) throw GsmcException(ErrorCode.INVALID_MEMBER_IDS_SIZE)

        val existingIds = memberPersistencePort.findAllByUserIdIn(ids).map { it.userId }.toSet()
        if (existingIds.isEmpty()) return emptyList()
        val summaries =
            scorePersistencePort
                .findPendingSummariesByUserIdIn(
                    existingIds.toList(),
                ).associateBy { it.memberId }
        return ids.filter { it in existingIds }.map { id ->
            summaries[id] ?: MemberPendingScore(id, 0, null)
        }
    }
}
