package team.incube.gsmc.domain.score.port.out

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.MemberPendingScore
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreCalculationRow
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.SearchPendingScoresQuery
import team.incube.gsmc.domain.score.SearchRejectedScoresQuery
import team.incube.gsmc.domain.score.SearchReviewScoresQuery

/**
 * 점수 요청 영속성을 추상화하는 아웃바운드 포트 인터페이스입니다.
 * [Score]를 반환하는 조회는 category/evidence/file을 함께 채운다. 총점 계산만 필요한 경로는
 * 증빙·첨부 파일을 싣지 않는 [findCalculationRowsByUserIdIn]을 사용한다.
 */
interface ScorePersistencePort {
    /** 여러 회원의 현재 심사 대기 건수와 최근 수정 시각을 한 번에 조회한다. */
    fun findPendingSummariesByUserIdIn(userIds: List<Long>): List<MemberPendingScore>

    /** 사용자의 DataGSM 프로젝트별 점수 상태를 조회한다. 중복 시 승인, 심사 중, 미완료, 반려 순으로 반환한다. */
    fun findStatusesByUserIdAndDgProjectIds(
        userId: Long,
        dgProjectIds: List<Long>,
    ): Map<Long, ScoreStatus>

    /**
     * ID로 점수 요청을 조회한다.
     *
     * @param scoreId 조회할 점수 요청 ID
     * @return 해당 점수 요청, 없으면 null
     */
    fun findById(scoreId: Long): Score?

    /**
     * ID로 점수 요청을 조회하며, 조회한 행에 비관적 쓰기 락(`SELECT ... FOR UPDATE`)을 건다.
     *
     * 승인/거절처럼 "조회한 상태를 기준으로 판단해 갈아끼우는" 트랜잭션에서 동시 요청 간 lost update를
     * 막는 데 사용한다. 락 대상은 `score_tb` 행 하나로 한정되며, 연관된 category/user/evidence까지
     * 락이 번지지 않는다.
     *
     * @param scoreId 조회할 점수 요청 ID
     * @return 해당 점수 요청, 없으면 null
     */
    fun findByIdForUpdate(scoreId: Long): Score?

    /**
     * 특정 사용자의 모든 점수 요청을 조회한다.
     *
     * @param userId 조회할 사용자 ID
     * @return 해당 사용자의 점수 요청 목록
     */
    fun findAllByUserId(userId: Long): List<Score>

    /**
     * 여러 사용자의 모든 점수 요청을 한 번에 조회한다. 백분위 계산처럼 여러 사용자의 점수를 동시에
     * 필요로 하는 경우 사용한다.
     *
     * @param userIds 조회할 사용자 ID 목록
     * @return 해당 사용자들의 점수 요청 목록
     */
    fun findAllByUserIdIn(userIds: List<Long>): List<Score>

    /**
     * 여러 사용자의 점수를 총점 계산에 필요한 값만 담아 조회한다. 증빙·첨부 파일을 조인하지 않으므로
     * 백분위·총점처럼 사용자당 총점만 필요한 경로에서 [findAllByUserIdIn] 대신 사용한다.
     *
     * @param userIds 조회할 사용자 ID 목록
     * @return 해당 사용자들의 점수 계산용 행 목록
     */
    fun findCalculationRowsByUserIdIn(userIds: List<Long>): List<ScoreCalculationRow>

    /**
     * 특정 사용자가 특정 카테고리에 제출한 점수 요청 중 **아직 승인되지 않은** 건을 조회한다.
     * 재제출 시 덮어쓸 기존 row를 찾는 데 사용한다. 승인됐거나 새 승인에 밀려난([ScoreStatus.LOCKED]) 건은 제외한다.
     *
     * 비누적 카테고리는 승인 대기 중인 건이 사용자당 1건뿐이라 결과가 유일하다. 누적 카테고리는
     * 여러 건이 존재할 수 있어 결과가 임의의 1건이 되므로 호출하지 않는다
     * ([team.incube.gsmc.domain.score.service.support.AppendScoreSupport] 참고).
     *
     * @param userId 조회할 사용자 ID
     * @param categoryType 조회할 카테고리 유형
     * @return 조건에 맞는 점수 요청, 없으면 null
     */
    fun findUnapprovedByUserIdAndCategoryType(
        userId: Long,
        categoryType: CategoryType,
    ): Score?

    /**
     * 특정 사용자가 특정 카테고리에서 **이미 승인받은** 점수 요청을 조회한다.
     * 비누적 카테고리에서 새 점수를 승인할 때 밀려날 기존 승인 건을 찾는 데 사용한다.
     *
     * 비누적 카테고리는 승인된 건이 사용자당 1건뿐이라 결과가 유일하다.
     *
     * @param userId 조회할 사용자 ID
     * @param categoryType 조회할 카테고리 유형
     * @return 조건에 맞는 점수 요청, 없으면 null
     */
    fun findApprovedByUserIdAndCategoryType(
        userId: Long,
        categoryType: CategoryType,
    ): Score?

    /**
     * 특정 사용자가 특정 카테고리에서 새 승인에 밀려난([ScoreStatus.SUPERSEDED]) 점수 중 가장 최근에 밀려난 건을 조회한다.
     * 비누적 카테고리의 승인이 취소·반려될 때 다시 `APPROVED`로 복구할 점수를 찾는 데 사용한다.
     *
     * @param userId 조회할 사용자 ID
     * @param categoryType 조회할 카테고리 유형
     * @return 가장 최근에 밀려난 점수 요청, 없으면 null
     */
    fun findLatestSupersededByUserIdAndCategoryType(
        userId: Long,
        categoryType: CategoryType,
    ): Score?

    /**
     * 특정 사용자가 특정 DataGSM 프로젝트로 제출한 점수 요청을 조회한다.
     * [team.incube.gsmc.domain.category.CategoryType.PROJECT_PARTICIPATION] 카테고리의 중복 제출 판단에 사용한다.
     *
     * @param userId 조회할 사용자 ID
     * @param dgProjectId 조회할 DataGSM 프로젝트 ID
     * @return 해당 점수 요청, 없으면 null
     */
    fun findByUserIdAndDgProjectId(
        userId: Long,
        dgProjectId: Long,
    ): Score?

    /**
     * 특정 DataGSM 프로젝트로 제출된 모든 사용자의 점수 요청을 조회한다. 같은 프로젝트로 제출한
     * 사람들을 모아보는 교사용 조회에 사용한다.
     *
     * @param dgProjectId 조회할 DataGSM 프로젝트 ID
     * @return 해당 프로젝트로 제출된 점수 요청 목록
     */
    fun findAllByDgProjectId(dgProjectId: Long): List<Score>

    /**
     * 조건에 맞는 심사 대기(PENDING) 점수를 최근 수정 순으로 한 페이지 조회한다.
     * 수정 시각이 같으면 점수 ID 내림차순으로 정렬해 페이지 사이 순서를 고정한다.
     *
     * @param query 검색 조건과 페이지 정보
     * @return 해당 페이지의 심사 대기 점수 목록
     */
    fun findAllPendingBySearchCondition(query: SearchPendingScoresQuery): List<Score>

    /**
     * 조건에 맞는 심사 대기(PENDING) 점수의 전체 개수를 조회한다.
     *
     * @param query 검색 조건 (페이지 정보는 무시한다)
     * @return 조건에 맞는 전체 개수
     */
    fun countPendingBySearchCondition(query: SearchPendingScoresQuery): Long

    /**
     * 조건에 맞는 심사 대상 점수를 최근 수정 순으로 한 페이지 조회한다.
     * 수정 시각이 같으면 점수 ID 내림차순으로 정렬해 페이지 사이 순서를 고정한다.
     * 이름과 검색어는 부분 일치이며, 검색어는 활동명·증빙자료 제목·증빙자료 내용 중 하나에 포함되면 된다.
     *
     * @param query 정규화된 검색 조건과 페이지 정보 — 상태 조건은 비어 있지 않아야 한다
     * @return 해당 페이지의 점수 목록
     */
    fun findAllReviewBySearchCondition(query: SearchReviewScoresQuery): List<Score>

    /**
     * 조건에 맞는 심사 대상 점수의 전체 개수를 조회한다.
     *
     * @param query 정규화된 검색 조건 (페이지 정보는 무시한다)
     * @return 조건에 맞는 전체 개수
     */
    fun countReviewBySearchCondition(query: SearchReviewScoresQuery): Long

    /**
     * 조건에 맞는 반려(REJECTED) 점수를 최근 수정(반려) 순으로 한 페이지 조회한다.
     * 수정 시각이 같으면 점수 ID 내림차순으로 정렬해 페이지 사이 순서를 고정한다.
     *
     * @param query 검색 조건과 페이지 정보
     * @return 해당 페이지의 반려 점수 목록
     */
    fun findAllRejectedBySearchCondition(query: SearchRejectedScoresQuery): List<Score>

    /**
     * 조건에 맞는 반려(REJECTED) 점수의 전체 개수를 조회한다.
     *
     * @param query 검색 조건 (페이지 정보는 무시한다)
     * @return 조건에 맞는 전체 개수
     */
    fun countRejectedBySearchCondition(query: SearchRejectedScoresQuery): Long

    /** 특정 사용자가 내부 Project에 연결한 점수 요청을 조회한다. */
    fun findByUserIdAndProjectId(
        userId: Long,
        projectId: Long,
    ): Score?

    /**
     * 점수 요청을 저장한다. [score]의 scoreId가 기존 점수 요청의 ID와 같으면 값을 갈아끼우고(update),
     * 0이면 새로 생성한다(insert).
     *
     * @param score 저장할 점수 요청 도메인 객체
     * @return 저장된 점수 요청 도메인 객체
     */
    fun save(score: Score): Score

    /**
     * ID로 점수 요청을 삭제한다.
     *
     * @param scoreId 삭제할 점수 요청 ID
     */
    fun deleteById(scoreId: Long)

    fun unlinkEvidence(evidenceId: Long)

    /**
     * 증빙이 승인(`APPROVED`) 상태의 점수 요청에 연결되어 있는지 확인한다. 이미 심사가 끝난
     * 점수 요청의 증빙이 임의로 수정·삭제되어 감사 추적이 깨지는 것을 막는 데 사용한다.
     *
     * 반드시 트랜잭션 안에서 호출해야 하며, 증빙에 연결된 점수 행에 비관적 쓰기 락을 건다. 승인/거절
     * 트랜잭션과 같은 행을 잠그므로, 진행 중인 심사가 있으면 그 커밋 이후의 상태로 판단한다. 락은 호출한
     * 트랜잭션이 끝날 때까지 유지되어 이후의 수정·삭제와 심사가 겹치지 않는다.
     *
     * @param evidenceId 확인할 증빙 ID
     * @return 승인된 점수 요청에 연결되어 있으면 true
     */
    fun isEvidenceLinkedToApprovedScore(evidenceId: Long): Boolean

    /** Project 삭제 전에 점수의 Project 연결만 해제한다. */
    fun unlinkProject(projectId: Long)
}
