package team.incube.gsmc.domain.file.adapter.web

import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import team.incube.gsmc.domain.file.port.`in`.SearchEvidenceDocumentsUseCase

/**
 * 교사용 증빙 서류 모아보기 GraphQL Query 리졸버입니다.
 * UseCase에 위임하는 것 외의 비즈니스 로직은 갖지 않습니다.
 */
@Controller
class EvidenceDocumentWebAdapter(
    private val searchEvidenceDocumentsUseCase: SearchEvidenceDocumentsUseCase,
) {
    @QueryMapping
    fun evidenceDocuments(
        @Argument input: SearchEvidenceDocumentInput,
    ): EvidenceDocumentPagePayload = searchEvidenceDocumentsUseCase.execute(input.toQuery()).toPayload()
}
