package team.incube.gsmc.domain.member.adapter.web

import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import team.incube.gsmc.domain.member.port.`in`.FetchMyHomeroomUseCase
import team.incube.gsmc.domain.member.port.`in`.ModifyMyHomeroomUseCase

/**
 * 교사 담임 학급 조회·저장 GraphQL 리졸버입니다.
 * 각 요청을 대응하는 UseCase에 위임하는 것 외의 비즈니스 로직은 갖지 않습니다.
 */
@Controller
class HomeroomWebAdapter(
    private val fetchMyHomeroomUseCase: FetchMyHomeroomUseCase,
    private val modifyMyHomeroomUseCase: ModifyMyHomeroomUseCase,
) {
    @QueryMapping
    fun myHomeroom(): HomeroomPayload = fetchMyHomeroomUseCase.execute().toPayload()

    @MutationMapping
    fun updateMyHomeroom(
        @Argument input: UpdateMyHomeroomInput,
    ): HomeroomPayload = modifyMyHomeroomUseCase.execute(input.grade, input.classNumber).toPayload()
}
