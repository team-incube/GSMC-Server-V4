package team.incube.gsmc.domain.file.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.file.EvidenceDocumentSearchResult
import team.incube.gsmc.domain.file.SearchEvidenceDocumentsQuery
import team.incube.gsmc.domain.file.port.`in`.SearchEvidenceDocumentsUseCase
import team.incube.gsmc.domain.file.port.out.EvidenceDocumentPersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

/**
 * 교사용 증빙 서류 모아보기 유스케이스 구현 클래스입니다. 교사 이상 권한만 호출할 수 있습니다.
 */
@Port(direction = PortDirection.INBOUND)
class SearchEvidenceDocumentsService(
    private val evidenceDocumentPersistencePort: EvidenceDocumentPersistencePort,
    private val memberUtil: MemberUtil,
) : SearchEvidenceDocumentsUseCase {
    /**
     * 서류 종류는 앞뒤 공백을 지우고, 비어 있으면 조건에서 뺀다.
     *
     * @throws GsmcException 교사 이상이 아니면 [ErrorCode.FORBIDDEN], 학년이 1~3을 벗어나면 [ErrorCode.INVALID_GRADE],
     * 반이 1~4를 벗어나면 [ErrorCode.INVALID_CLASS_NUMBER], 페이지 번호가 음수면 [ErrorCode.INVALID_PAGE],
     * 페이지 크기가 1~100을 벗어나면 [ErrorCode.INVALID_PAGE_SIZE]
     */
    @Transactional(readOnly = true)
    override fun execute(query: SearchEvidenceDocumentsQuery): EvidenceDocumentSearchResult {
        memberUtil.requireTeacherOrAbove()
        if (query.grade != null && query.grade !in GRADE_RANGE) throw GsmcException(ErrorCode.INVALID_GRADE)
        if (query.classNumber != null && query.classNumber !in CLASS_NUMBER_RANGE) {
            throw GsmcException(ErrorCode.INVALID_CLASS_NUMBER)
        }
        if (query.page < 0) throw GsmcException(ErrorCode.INVALID_PAGE)
        if (query.limit !in 1..MAX_PAGE_SIZE) throw GsmcException(ErrorCode.INVALID_PAGE_SIZE)

        val normalized = query.copy(documentType = query.documentType?.trim()?.ifEmpty { null })
        val items = evidenceDocumentPersistencePort.findAllBySearchCondition(normalized)
        val totalElements = evidenceDocumentPersistencePort.countBySearchCondition(normalized)
        val totalPages = ((totalElements + query.limit - 1) / query.limit).toInt()
        return EvidenceDocumentSearchResult(items, totalElements, totalPages)
    }

    private companion object {
        const val MAX_PAGE_SIZE = 100
        val GRADE_RANGE = 1..3
        val CLASS_NUMBER_RANGE = 1..4
    }
}
