package team.incube.gsmc.domain.score.adapter.web

import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import team.incube.gsmc.domain.score.port.`in`.FetchScoreRankingUseCase

/**
 * 반·학년 순위 조회 GraphQL Query 리졸버입니다.
 * UseCase에 위임하는 것 외의 비즈니스 로직은 갖지 않습니다.
 */
@Controller
class ScoreRankingWebAdapter(
    private val fetchScoreRankingUseCase: FetchScoreRankingUseCase,
) {
    @QueryMapping
    fun scoreRanking(
        @Argument input: SearchScoreRankingInput,
    ): List<ScoreRankingPayload> = fetchScoreRankingUseCase.execute(input.toQuery()).map { it.toPayload() }
}
