@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.score.port.`in`

import team.incube.gsmc.domain.score.MemberPendingScore

interface FetchMemberPendingScoresUseCase {
    fun execute(memberIds: List<Long>): List<MemberPendingScore>
}
