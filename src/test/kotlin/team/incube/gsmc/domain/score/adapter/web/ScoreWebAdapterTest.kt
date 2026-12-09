package team.incube.gsmc.domain.score.adapter.web

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import team.incube.gsmc.domain.score.MemberPendingScore
import team.incube.gsmc.domain.score.port.`in`.AppendMyScoreOnlyUseCase
import team.incube.gsmc.domain.score.port.`in`.AppendMyScoreWithFileUseCase
import team.incube.gsmc.domain.score.port.`in`.AppendMyScoreWithValueUseCase
import team.incube.gsmc.domain.score.port.`in`.ApproveScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMemberPendingScoresUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyPercentInClassUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyPercentInGradeUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyScoresByCategoryUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyScoresUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchMyTotalScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchPendingScoresUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchScoresByCategoryUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchScoresByDgProjectIdUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchTotalScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.FetchTotalScoresUseCase
import team.incube.gsmc.domain.score.port.`in`.ModifyMyScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.RejectScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.RemoveScoreUseCase
import team.incube.gsmc.domain.score.port.`in`.SubmitProjectParticipationUseCase

class ScoreWebAdapterTest :
    BehaviorSpec({
        val useCase = mockk<FetchMemberPendingScoresUseCase>()
        val adapter =
            ScoreWebAdapter(
                mockk<FetchMyScoresUseCase>(),
                mockk<FetchScoreUseCase>(),
                mockk<FetchMyScoresByCategoryUseCase>(),
                mockk<FetchScoresByCategoryUseCase>(),
                mockk<FetchMyTotalScoreUseCase>(),
                mockk<FetchTotalScoreUseCase>(),
                mockk<FetchTotalScoresUseCase>(),
                useCase,
                mockk<FetchMyPercentInClassUseCase>(),
                mockk<FetchMyPercentInGradeUseCase>(),
                mockk<FetchScoresByDgProjectIdUseCase>(),
                mockk<FetchPendingScoresUseCase>(),
                mockk<AppendMyScoreWithFileUseCase>(),
                mockk<AppendMyScoreWithValueUseCase>(),
                mockk<AppendMyScoreOnlyUseCase>(),
                mockk<SubmitProjectParticipationUseCase>(),
                mockk<ModifyMyScoreUseCase>(),
                mockk<ApproveScoreUseCase>(),
                mockk<RejectScoreUseCase>(),
                mockk<RemoveScoreUseCase>(),
            )

        Given("회원별 대기 정보 쿼리를 호출하면") {
            Then("입력 ID를 유스케이스에 전달하고 결과를 반환한다") {
                val expected = listOf(MemberPendingScore(1L, 0, null))
                every { useCase.execute(listOf(1L)) } returns expected
                adapter.memberPendingScores(listOf(1L)) shouldBe expected
                verify(exactly = 1) { useCase.execute(listOf(1L)) }
            }
        }
    })
