package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.member.adapter.web.MemberPayload
import team.incube.gsmc.domain.member.adapter.web.toPayload
import team.incube.gsmc.domain.score.ScoreRejectionDetail
import team.incube.gsmc.domain.score.ScoreRejectionSnapshot
import team.incube.gsmc.domain.score.ScoreStatus
import java.time.LocalDateTime

/**
 * 교사용 반려 사례 상세 GraphQL 응답 DTO입니다. 반려 당시 기록과 원본 점수의 현재 상태를 분리해 담습니다.
 */
data class ScoreRejectionDetailPayload(
    val rejectionId: Long,
    val categoryType: CategoryType,
    val categoryKoreanName: String,
    val activityName: String?,
    val rejectionReason: String,
    val rejectedAt: LocalDateTime,
    val snapshotAvailable: Boolean,
    val snapshot: ScoreRejectionSnapshot?,
    val files: List<ScoreRejectionSnapshotFilePayload>,
    val currentScore: ScoreRejectionCurrentScorePayload?,
)

/** 반려 당시 첨부 파일 한 건입니다. 지금은 삭제된 파일이면 [file]이 null입니다. */
data class ScoreRejectionSnapshotFilePayload(
    val fileId: Long,
    val displayName: String,
    val documentType: String?,
    val deleted: Boolean,
    val file: File?,
)

/** 반려 사례와 연결된 원본 점수의 현재 상태입니다. */
data class ScoreRejectionCurrentScorePayload(
    val scoreId: Long,
    val scoreStatus: ScoreStatus,
    val student: MemberPayload?,
)

fun ScoreRejectionDetail.toPayload(): ScoreRejectionDetailPayload =
    ScoreRejectionDetailPayload(
        rejectionId = rejection.rejectionId,
        categoryType = rejection.categoryType,
        categoryKoreanName = rejection.categoryKoreanName,
        activityName = rejection.activityName,
        rejectionReason = rejection.rejectionReason,
        rejectedAt = rejection.rejectedAt,
        snapshotAvailable = rejection.snapshot != null,
        snapshot = rejection.snapshot,
        files =
            files.map { (snapshotFile, file) ->
                ScoreRejectionSnapshotFilePayload(
                    fileId = snapshotFile.fileId,
                    displayName = snapshotFile.displayName,
                    documentType = snapshotFile.documentType,
                    deleted = file == null,
                    file = file,
                )
            },
        currentScore =
            currentScore?.let {
                ScoreRejectionCurrentScorePayload(it.scoreId, it.scoreStatus, student?.toPayload())
            },
    )
