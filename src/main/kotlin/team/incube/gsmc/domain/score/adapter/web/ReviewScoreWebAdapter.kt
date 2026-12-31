package team.incube.gsmc.domain.score.adapter.web

import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import team.incube.gsmc.domain.score.port.`in`.SearchReviewScoresUseCase

/**
 * 교사용 심사 점수 검색 GraphQL Query 리졸버입니다.
 * UseCase에 위임하는 것 외의 비즈니스 로직은 갖지 않습니다.
 */
@Controller
class ReviewScoreWebAdapter(
    private val searchReviewScoresUseCase: SearchReviewScoresUseCase,
) {
    @QueryMapping
    fun reviewScores(
        @Argument input: SearchReviewScoreInput,
    ): ReviewScorePagePayload = searchReviewScoresUseCase.execute(input.toQuery()).toPayload()
}
