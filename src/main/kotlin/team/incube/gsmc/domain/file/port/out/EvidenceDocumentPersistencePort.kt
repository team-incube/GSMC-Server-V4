package team.incube.gsmc.domain.file.port.out

import team.incube.gsmc.domain.file.EvidenceDocument
import team.incube.gsmc.domain.file.SearchEvidenceDocumentsQuery

/**
 * 점수에 제출된 증빙 파일 조회를 추상화하는 아웃바운드 포트 인터페이스입니다.
 * 점수에 직접 첨부한 파일과 점수의 증빙자료에 첨부한 파일을 모두 대상으로 한다.
 */
interface EvidenceDocumentPersistencePort {
    /** 조건에 맞는 증빙 파일을 학년·반·번호 순, 같은 학생은 최근 파일 순으로 한 페이지 조회한다. */
    fun findAllBySearchCondition(query: SearchEvidenceDocumentsQuery): List<EvidenceDocument>

    /** 조건에 맞는 증빙 파일 수를 센다. */
    fun countBySearchCondition(query: SearchEvidenceDocumentsQuery): Long
}
