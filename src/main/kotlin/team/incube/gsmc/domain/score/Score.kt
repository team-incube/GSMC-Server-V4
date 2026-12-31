package team.incube.gsmc.domain.score

import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.evidence.Evidence
import team.incube.gsmc.domain.file.File
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 점수 요청 도메인 모델
 *
 * 인프라 의존성 없는 순수 도메인 객체로, 서비스 계층의 비즈니스 로직이 이 객체를 통해 점수 요청을 다룬다.
 * [evidence]는 증빙 자료가 필요한 카테고리에서만 연결되며, [files]는 증빙 자료 없이 파일만 첨부하는
 * 카테고리([team.incube.gsmc.domain.category.EvidenceType.FILE])에서 사용된다.
 * DB 연동이 필요한 경우 [team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreJpaEntity]로 변환한다.
 *
 * @param scoreId 점수 요청 고유 식별자
 * @param userId 점수를 요청한 사용자 ID
 * @param category 점수가 속한 카테고리
 * @param evidence 연결된 근거 자료
 * @param files 직접 첨부된 파일 목록 — 파일 ID 오름차순이며 최대 [ScoreFiles.MAX_COUNT]개, 없으면 빈 목록
 * @param scoreStatus 심사 상태
 * @param activityName 활동명
 * @param scoreValue 인정 점수 값
 * @param rejectionReason 반려 사유
 * @param dgProjectId 연결된 DataGSM 프로젝트 ID — [team.incube.gsmc.domain.category.CategoryType.PROJECT_PARTICIPATION]
 * 카테고리에서만 값이 있고, 그 외 카테고리는 항상 null
 * @param createdAt 최초 등록 일시
 * @param updatedAt 최종 수정 일시
 * @param submittedCategoryType 제출 시점의 원본 카테고리 유형 — JLPT/JPT처럼 TOEIC과 저장 행을
 * 공유하는 카테고리에서, 실제로 제출된 시험 종류를 감사(audit) 목적으로 보존한다. `category.categoryType`과
 * 같은 경우(TOEIC을 직접 제출한 경우 등)는 중복이라 항상 null로 둔다.
 * @param activityDate 학생이 입력한 실제 활동일 — 당해연도 카테고리([ActivityPeriodPolicy.ANNUAL_CATEGORY_TYPES])는
 * 필수이며, 이 필드가 생기기 전에 저장된 점수는 null이다
 * @param activityPeriodPolicyVersion 활동 기간 검증에 적용된 [ActivityPeriodPolicy.VERSION], 검증 대상이 아니면 null
 * @param competitionType 수상경력([team.incube.gsmc.domain.category.CategoryType.AWARD]) 점수의 대회 종류 —
 * 그 외 카테고리이거나 입력하지 않은 경우, 이 필드가 생기기 전에 저장된 점수는 null
 * @param supersededAt 비누적 카테고리에서 새 승인에 밀려 [ScoreStatus.SUPERSEDED]가 된 시각 — 복구 대상을 고르는 기준이며, 그 외 상태는 null
 * @param reviewedAt 교사가 마지막으로 승인·반려를 결정한 시각 — 수정·재제출·심사 취소로 바뀌지 않으며, 이 필드가 생기기 전에 심사된 점수는 null
 * @param version 제출·심사 버전 — 기존 행을 저장할 때마다 1씩 올라, 오래된 화면에서 보낸 심사 요청을 가려낸다
 * @see ScoreStatus
 */
data class Score(
    val scoreId: Long,
    val userId: Long,
    override val category: Category,
    val evidence: Evidence?,
    val files: List<File>,
    override val scoreStatus: ScoreStatus,
    val activityName: String?,
    override val scoreValue: Int?,
    val rejectionReason: String?,
    val dgProjectId: Long?,
    val createdAt: LocalDateTime,
    override val updatedAt: LocalDateTime,
    val projectId: Long? = null,
    val submittedCategoryType: CategoryType? = null,
    val activityDate: LocalDate? = null,
    val activityPeriodPolicyVersion: String? = null,
    val competitionType: AwardCompetitionType? = null,
    val supersededAt: LocalDateTime? = null,
    val reviewedAt: LocalDateTime? = null,
    val version: Long = 0,
) : ScoreCalculationSource {
    /** 직접 첨부된 첫 번째 파일. 파일을 하나만 받던 시절의 GraphQL `Score.file` 호환용이다. */
    val file: File?
        get() = files.firstOrNull()
}
