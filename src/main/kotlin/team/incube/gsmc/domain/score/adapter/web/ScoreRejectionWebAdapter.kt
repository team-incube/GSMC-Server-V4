package team.incube.gsmc.domain.score.adapter.web

import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import team.incube.gsmc.domain.score.port.`in`.SearchScoreRejectionsUseCase

/**
 * 점수 반려 사례 검색 GraphQL Query 리졸버입니다.
 * UseCase에 위임하는 것 외의 비즈니스 로직은 갖지 않습니다.
 */
@Controller
class ScoreRejectionWebAdapter(
    private val searchScoreRejectionsUseCase: SearchScoreRejectionsUseCase,
) {
    @QueryMapping
    fun scoreRejections(
        @Argument input: SearchScoreRejectionInput,
    ): ScoreRejectionPagePayload = searchScoreRejectionsUseCase.execute(input.toQuery()).toPayload()
}
