package team.incube.gsmc.domain.score

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.user.User
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 점수 반려 사례
 *
 * 반려될 때마다 하나씩 남는 이력으로, 원본 점수가 재제출·삭제되어도 유지된다.
 * 내년 운영 안내 자료용이므로 학생 식별 정보는 담지 않는다.
 *
 * @param rejectionId 반려 사례 식별자
 * @param scoreId 원본 점수 식별자 (추적용)
 * @param categoryType 표시용 카테고리 유형 — JLPT·JPT는 신청 당시 시험 종류
 * @param categoryKoreanName 표시용 카테고리 한글명 — JLPT·JPT는 시험 종류 이름
 * @param activityName 활동명
 * @param rejectionReason 반려 사유
 * @param rejectedAt 반려 일시
 * @param snapshot 반려 시점의 제출 내용·첨부 파일, 스냅샷 저장 전 반려 사례는 null
 */
data class ScoreRejection(
    val rejectionId: Long,
    val scoreId: Long?,
    val categoryType: CategoryType,
    val categoryKoreanName: String,
    val activityName: String?,
    val rejectionReason: String,
    val rejectedAt: LocalDateTime,
    val snapshot: ScoreRejectionSnapshot? = null,
) {
    companion object {
        /** 반려된 [score]로 새 반려 사례를 만든다. */
        fun of(
            score: Score,
            rejectionReason: String,
            rejectedAt: LocalDateTime,
        ): ScoreRejection =
            ScoreRejection(
                rejectionId = 0,
                scoreId = score.scoreId,
                categoryType = score.submittedCategoryType ?: score.category.categoryType,
                categoryKoreanName = score.submittedCategoryType?.name ?: score.category.categoryKoreanName,
                activityName = score.activityName,
                rejectionReason = rejectionReason,
                rejectedAt = rejectedAt,
                snapshot = ScoreRejectionSnapshot.of(score),
            )
    }
}

/**
 * 반려 시점의 제출 내용 스냅샷
 *
 * 학생이 재제출·삭제해도 당시 내용을 보여 주기 위해 반려 사례에 함께 보존한다. 파일은 메타데이터만 담으며,
 * 실제 파일은 나중에 삭제될 수 있다.
 *
 * @param scoreValue 제출한 점수 값
 * @param submittedCategoryType 제출 시점의 원본 카테고리 유형
 * @param activityDate 활동일
 * @param competitionType 대회 종류
 * @param evidenceTitle 증빙 자료 제목, 증빙 자료가 없으면 null
 * @param evidenceContent 증빙 자료 내용, 증빙 자료가 없으면 null
 * @param files 직접 첨부 파일과 증빙 자료 파일
 */
data class ScoreRejectionSnapshot(
    val scoreValue: Int?,
    val submittedCategoryType: CategoryType?,
    val activityDate: LocalDate?,
    val competitionType: AwardCompetitionType?,
    val evidenceTitle: String?,
    val evidenceContent: String?,
    val files: List<ScoreRejectionSnapshotFile>,
) {
    companion object {
        fun of(score: Score): ScoreRejectionSnapshot =
            ScoreRejectionSnapshot(
                scoreValue = score.scoreValue,
                submittedCategoryType = score.submittedCategoryType,
                activityDate = score.activityDate,
                competitionType = score.competitionType,
                evidenceTitle = score.evidence?.evidenceTitle,
                evidenceContent = score.evidence?.evidenceContent,
                files =
                    (score.files + score.evidence?.files.orEmpty())
                        .map { ScoreRejectionSnapshotFile(it.fileId, it.displayName, it.documentType) },
            )
    }
}

/**
 * 반려 시점에 첨부되어 있던 파일의 메타데이터
 *
 * @param fileId 파일 식별자
 * @param displayName 당시 표시용 파일명
 * @param documentType 당시 서류 종류
 */
data class ScoreRejectionSnapshotFile(
    val fileId: Long,
    val displayName: String,
    val documentType: String?,
)

/**
 * 교사용 반려 사례 상세
 *
 * 반려 당시 기록([rejection])과 원본 점수의 현재 상태([currentScore])를 구분해 담는다.
 *
 * @param rejection 반려 사례 (당시 스냅샷 포함)
 * @param files 스냅샷 파일별 현재 파일, 삭제되었으면 null
 * @param currentScore 원본 점수의 현재 상태, 점수가 삭제되었거나 추적할 수 없으면 null
 * @param student 원본 점수를 제출한 학생, 현재 점수를 찾지 못하면 null
 */
data class ScoreRejectionDetail(
    val rejection: ScoreRejection,
    val files: List<Pair<ScoreRejectionSnapshotFile, File?>>,
    val currentScore: Score?,
    val student: User?,
)

/**
 * 반려 사례 검색 조건
 *
 * @param year 반려 연도, null이면 전체
 * @param categoryType 카테고리 유형, null이면 전체
 * @param limit 페이지 크기 (1~100)
 * @param page 0부터 시작하는 페이지 번호
 * @param keyword 활동명·반려 사유 부분 일치 검색어, null이면 전체
 */
data class SearchScoreRejectionsQuery(
    val year: Int?,
    val categoryType: CategoryType?,
    val limit: Int,
    val page: Int,
    val keyword: String? = null,
)

/**
 * 반려 사례 검색 결과
 *
 * @param items 현재 페이지의 반려 사례 목록
 * @param totalElements 전체 결과 수
 * @param totalPages 전체 페이지 수
 */
data class ScoreRejectionSearchResult(
    val items: List<ScoreRejection>,
    val totalElements: Long,
    val totalPages: Int,
)
