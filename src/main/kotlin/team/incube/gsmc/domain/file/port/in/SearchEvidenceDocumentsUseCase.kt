@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.file.port.`in`

import team.incube.gsmc.domain.file.EvidenceDocumentSearchResult
import team.incube.gsmc.domain.file.SearchEvidenceDocumentsQuery

/**
 * 교사용 증빙 서류 모아보기 유스케이스 인터페이스입니다.
 */
interface SearchEvidenceDocumentsUseCase {
    /**
     * 점수에 제출된 증빙 파일을 학년·반·카테고리·서류 종류·점수 상태로 걸러 페이지 단위로 조회한다.
     *
     * @param query 검색 조건
     * @return 증빙 서류 페이지
     */
    fun execute(query: SearchEvidenceDocumentsQuery): EvidenceDocumentSearchResult
}
