package team.incube.gsmc.domain.score.adapter.out.persistence

import com.querydsl.core.types.OrderSpecifier
import com.querydsl.core.types.Predicate
import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.core.types.dsl.CaseBuilder
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.EntityManager
import org.springframework.dao.DataIntegrityViolationException
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.adapter.out.persistence.entity.CategoryJpaEntity
import team.incube.gsmc.domain.evidence.adapter.out.persistence.entity.EvidenceJpaEntity
import team.incube.gsmc.domain.evidence.adapter.out.persistence.entity.QEvidenceJpaEntity
import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.file.adapter.out.persistence.entity.QFileJpaEntity.fileJpaEntity
import team.incube.gsmc.domain.file.adapter.out.persistence.entity.toDomain
import team.incube.gsmc.domain.file.adapter.out.persistence.repository.FileJpaRepository
import team.incube.gsmc.domain.project.adapter.out.persistence.entity.ProjectJpaEntity
import team.incube.gsmc.domain.score.MemberPendingScore
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreCalculationRow
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.SearchPendingScoresQuery
import team.incube.gsmc.domain.score.SearchRejectedScoresQuery
import team.incube.gsmc.domain.score.SearchReviewScoresQuery
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.QScoreJpaEntity.scoreJpaEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.QScoreUniqueSlotJpaEntity.scoreUniqueSlotJpaEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreJpaEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreSlotKind
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreUniqueSlotJpaEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.toDomain
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.toEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.repository.ScoreJpaRepository
import team.incube.gsmc.domain.score.adapter.out.persistence.repository.ScoreUniqueSlotJpaRepository
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.user.adapter.out.persistence.entity.UserJpaEntity
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.adapter.Adapter
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import java.time.LocalDateTime

private val projectScorePriority =
    CaseBuilder()
        .`when`(scoreJpaEntity.scoreStatus.eq(ScoreStatus.APPROVED))
        .then(0)
        .`when`(scoreJpaEntity.scoreStatus.eq(ScoreStatus.PENDING))
        .then(1)
        .`when`(scoreJpaEntity.scoreStatus.eq(ScoreStatus.INCOMPLETE))
        .then(2)
        .otherwise(3)

/** 심사 점수 검색에서 증빙자료 조건을 걸기 위한 left join 별칭 */
private val reviewEvidence = QEvidenceJpaEntity("reviewEvidence")

/**
 * 점수 요청 영속성 처리를 담당하는 아웃바운드 어댑터 클래스입니다.
 * [ScorePersistencePort]를 구현하며, QueryDSL로 user/category/evidence를 fetch join하여 조회합니다.
 * 변환 시 식별자만 읽는 연관(`project.projectId`, `evidence.user.userId` 등)은 fetch join하지 않습니다.
 * Hibernate는 미초기화 프록시의 식별자 getter 호출에 초기화 없이 FK 값을 반환하므로 FIELD Access에서도
 * 추가 쿼리가 발생하지 않습니다(#144에서 실측).
 * [ScoreJpaEntity]는 [team.incube.gsmc.domain.file.adapter.out.persistence.entity.FileJpaEntity]에 대한
 * 참조가 없어(역방향 연관관계), 첨부 파일은 별도 쿼리로 조회 후 병합합니다.
 * 연결된 근거 자료의 첨부 파일도 같은 이유로 [FileJpaRepository]로 별도 조회해 `Evidence.files`에 채웁니다.
 * 채우지 않으면 진입점에 따라 같은 근거 자료의 첨부가 빈 목록으로 응답됩니다(#179).
 * 총점 계산용 조회([findCalculationRowsByUserIdIn])는 예외로, 조인 없이 계산에 필요한 컬럼만 투영합니다.
 * 저장/삭제는 [ScoreJpaRepository]에, FK 참조 조립은 [EntityManager.getReference]에 위임합니다.
 * [findByIdForUpdate]는 비관적 락 조회로, [ScoreJpaRepository]의 fetch join 없는 락 쿼리로 `score_tb`
 * 행만 잠근 뒤 [findById]와 동일한 방식(연관 데이터 지연 로딩 + 별도 파일 조회)으로 도메인 객체를 조립합니다.
 */

@Adapter(direction = PortDirection.OUTBOUND)
class ScorePersistenceAdapter(
    private val queryFactory: JPAQueryFactory,
    private val scoreJpaRepository: ScoreJpaRepository,
    private val scoreUniqueSlotJpaRepository: ScoreUniqueSlotJpaRepository,
    private val fileJpaRepository: FileJpaRepository,
    private val entityManager: EntityManager,
) : ScorePersistencePort {
    override fun findPendingSummariesByUserIdIn(userIds: List<Long>): List<MemberPendingScore> {
        if (userIds.isEmpty()) return emptyList()
        return queryFactory
            .select(scoreJpaEntity.user.userId, scoreJpaEntity.count(), scoreJpaEntity.updatedAt.max())
            .from(scoreJpaEntity)
            .where(scoreJpaEntity.user.userId.`in`(userIds), scoreJpaEntity.scoreStatus.eq(ScoreStatus.PENDING))
            .groupBy(scoreJpaEntity.user.userId)
            .fetch()
            .map { row ->
                MemberPendingScore(
                    memberId = row.get(scoreJpaEntity.user.userId)!!,
                    pendingCount = row.get(scoreJpaEntity.count())!!.toInt(),
                    latestRequestedAt = row.get(scoreJpaEntity.updatedAt.max()),
                )
            }
    }

    override fun findStatusesByUserIdAndDgProjectIds(
        userId: Long,
        dgProjectIds: List<Long>,
    ): Map<Long, ScoreStatus> {
        if (dgProjectIds.isEmpty()) return emptyMap()

        val rows =
            queryFactory
                .select(scoreJpaEntity.dgProjectId, scoreJpaEntity.scoreStatus)
                .from(scoreJpaEntity)
                .where(
                    scoreJpaEntity.user.userId.eq(userId),
                    scoreJpaEntity.dgProjectId.`in`(dgProjectIds),
                ).orderBy(projectScorePriority.asc(), scoreJpaEntity.updatedAt.desc(), scoreJpaEntity.scoreId.desc())
                .fetch()

        val statuses = mutableMapOf<Long, ScoreStatus>()
        rows.forEach { row ->
            val projectId = row.get(scoreJpaEntity.dgProjectId) ?: return@forEach
            val status = row.get(scoreJpaEntity.scoreStatus) ?: return@forEach
            statuses.putIfAbsent(projectId, status)
        }
        return statuses
    }

    override fun findById(scoreId: Long): Score? {
        val entity =
            queryFactory
                .selectFrom(scoreJpaEntity)
                .join(scoreJpaEntity.user)
                .fetchJoin()
                .join(scoreJpaEntity.category)
                .fetchJoin()
                .leftJoin(scoreJpaEntity.evidence)
                .fetchJoin()
                .where(scoreJpaEntity.scoreId.eq(scoreId))
                .fetchOne() ?: return null

        return entity.toDomain(findFilesByScoreId(scoreId), findEvidenceFiles(entity))
    }

    override fun findByIdForUpdate(scoreId: Long): Score? {
        val entity = scoreJpaRepository.findByIdForUpdate(scoreId) ?: return null
        // 같은 트랜잭션에서 먼저 읽어 둔 엔티티면 락 쿼리가 옛 상태를 그대로 돌려주므로, 락을 잡은 뒤 다시 읽는다
        entityManager.refresh(entity)
        return entity.toDomain(findFilesByScoreId(scoreId), findEvidenceFiles(entity))
    }

    override fun findAllByUserId(userId: Long): List<Score> = findAllByUserIdIn(listOf(userId))

    override fun findAllByUserIdIn(userIds: List<Long>): List<Score> {
        if (userIds.isEmpty()) return emptyList()

        val entities =
            queryFactory
                .selectFrom(scoreJpaEntity)
                .join(scoreJpaEntity.user)
                .fetchJoin()
                .join(scoreJpaEntity.category)
                .fetchJoin()
                .leftJoin(scoreJpaEntity.evidence)
                .fetchJoin()
                .where(scoreJpaEntity.user.userId.`in`(userIds))
                .fetch()

        return toDomainsWithFiles(entities)
    }

    override fun findAllPendingBySearchCondition(query: SearchPendingScoresQuery): List<Score> {
        val entities =
            queryFactory
                .selectFrom(scoreJpaEntity)
                .join(scoreJpaEntity.user)
                .join(scoreJpaEntity.category)
                .fetchJoin()
                .leftJoin(scoreJpaEntity.evidence)
                .fetchJoin()
                .where(*buildPendingConditions(query).toTypedArray())
                .orderBy(scoreJpaEntity.updatedAt.desc(), scoreJpaEntity.scoreId.desc())
                .offset(query.page.toLong() * query.limit)
                .limit(query.limit.toLong())
                .fetch()

        return toDomainsWithFiles(entities)
    }

    override fun countPendingBySearchCondition(query: SearchPendingScoresQuery): Long =
        queryFactory
            .select(scoreJpaEntity.count())
            .from(scoreJpaEntity)
            .join(scoreJpaEntity.user)
            .join(scoreJpaEntity.category)
            .where(*buildPendingConditions(query).toTypedArray())
            .fetchOne() ?: 0L

    override fun findAllReviewBySearchCondition(query: SearchReviewScoresQuery): List<Score> {
        val entities =
            queryFactory
                .selectFrom(scoreJpaEntity)
                .join(scoreJpaEntity.user)
                .join(scoreJpaEntity.category)
                .fetchJoin()
                .leftJoin(scoreJpaEntity.evidence, reviewEvidence)
                .fetchJoin()
                .where(*buildReviewConditions(query).toTypedArray())
                .orderBy(scoreJpaEntity.updatedAt.desc(), scoreJpaEntity.scoreId.desc())
                .offset(query.page.toLong() * query.limit)
                .limit(query.limit.toLong())
                .fetch()

        return toDomainsWithFiles(entities)
    }

    override fun countReviewBySearchCondition(query: SearchReviewScoresQuery): Long =
        queryFactory
            .select(scoreJpaEntity.count())
            .from(scoreJpaEntity)
            .join(scoreJpaEntity.user)
            .join(scoreJpaEntity.category)
            .leftJoin(scoreJpaEntity.evidence, reviewEvidence)
            .where(*buildReviewConditions(query).toTypedArray())
            .fetchOne() ?: 0L

    override fun findAllRejectedBySearchCondition(query: SearchRejectedScoresQuery): List<Score> {
        val entities =
            queryFactory
                .selectFrom(scoreJpaEntity)
                .join(scoreJpaEntity.category)
                .fetchJoin()
                .leftJoin(scoreJpaEntity.evidence)
                .fetchJoin()
                .where(*buildRejectedConditions(query).toTypedArray())
                .orderBy(scoreJpaEntity.updatedAt.desc(), scoreJpaEntity.scoreId.desc())
                .offset(query.page.toLong() * query.limit)
                .limit(query.limit.toLong())
                .fetch()

        return toDomainsWithFiles(entities)
    }

    override fun countRejectedBySearchCondition(query: SearchRejectedScoresQuery): Long =
        queryFactory
            .select(scoreJpaEntity.count())
            .from(scoreJpaEntity)
            .join(scoreJpaEntity.category)
            .where(*buildRejectedConditions(query).toTypedArray())
            .fetchOne() ?: 0L

    /** 반려 사례 검색 조건 — 연도는 `updated_at` 범위 조건이라 `(score_status, updated_at)` 인덱스를 쓴다. */
    private fun buildRejectedConditions(query: SearchRejectedScoresQuery): List<BooleanExpression> =
        listOfNotNull(
            scoreJpaEntity.scoreStatus.eq(ScoreStatus.REJECTED),
            query.year?.let {
                scoreJpaEntity.updatedAt
                    .goe(LocalDateTime.of(it, 1, 1, 0, 0))
                    .and(scoreJpaEntity.updatedAt.lt(LocalDateTime.of(it + 1, 1, 1, 0, 0)))
            },
            query.categoryType?.let { categoryTypeCondition(it) },
        )

    /**
     * 심사 대기 점수 검색 조건을 QueryDSL의 동적 WHERE 조건 목록으로 변환한다. 값이 null인 조건은 제외된다.
     *
     * JLPT/JPT는 TOEIC 카테고리 행을 공유하고 실제 종류만 `submittedCategoryType`에 남으므로 그 값으로 거른다.
     * TOEIC은 JLPT/JPT를 제외하기 위해 `submittedCategoryType`이 null인 행만 대상으로 한다.
     */
    private fun buildPendingConditions(query: SearchPendingScoresQuery): List<BooleanExpression> =
        listOfNotNull(
            scoreJpaEntity.scoreStatus.eq(ScoreStatus.PENDING),
            query.grade?.let { scoreJpaEntity.user.userGrade.eq(it) },
            query.classNumber?.let { scoreJpaEntity.user.userClassNumber.eq(it) },
            query.name?.let { scoreJpaEntity.user.userName.eq(it) },
            query.categoryType?.let { categoryTypeCondition(it) },
        )

    /**
     * 심사 점수 검색 조건 — 이름과 검색어는 부분 일치다. QueryDSL의 `contains`는 `%`·`_`를 이스케이프해
     * 검색어에 들어간 와일드카드 문자를 글자 그대로 찾는다. 증빙자료 조건은 별칭을 붙인 left join([reviewEvidence])으로
     * 걸어, 경로 탐색이 암묵적 inner join이 되어 증빙자료가 없는 점수가 빠지지 않게 한다.
     */
    private fun buildReviewConditions(query: SearchReviewScoresQuery): List<BooleanExpression> =
        listOfNotNull(
            scoreJpaEntity.scoreStatus.`in`(query.statuses),
            query.grade?.let { scoreJpaEntity.user.userGrade.eq(it) },
            query.classNumber?.let { scoreJpaEntity.user.userClassNumber.eq(it) },
            query.name?.let { scoreJpaEntity.user.userName.contains(it) },
            query.categoryType?.let { categoryTypeCondition(it) },
            query.keyword?.let { keyword ->
                scoreJpaEntity.activityName
                    .contains(keyword)
                    .or(reviewEvidence.evidenceTitle.contains(keyword))
                    .or(reviewEvidence.evidenceContent.contains(keyword))
            },
        )

    private fun categoryTypeCondition(categoryType: CategoryType): BooleanExpression =
        when (categoryType) {
            CategoryType.JLPT, CategoryType.JPT -> {
                scoreJpaEntity.submittedCategoryType.eq(categoryType)
            }

            CategoryType.TOEIC -> {
                scoreJpaEntity.category.categoryType
                    .eq(CategoryType.TOEIC)
                    .and(scoreJpaEntity.submittedCategoryType.isNull)
            }

            else -> {
                scoreJpaEntity.category.categoryType.eq(categoryType)
            }
        }

    override fun findCalculationRowsByUserIdIn(userIds: List<Long>): List<ScoreCalculationRow> {
        if (userIds.isEmpty()) return emptyList()
        return queryFactory.fetchScoreCalculationRows(scoreJpaEntity.user.userId.`in`(userIds))
    }

    override fun findUnapprovedByUserIdAndCategoryType(
        userId: Long,
        categoryType: CategoryType,
    ): Score? = findByUserIdAndCategoryType(userId, categoryType, scoreJpaEntity.scoreStatus.notIn(ScoreStatus.LOCKED))

    override fun findApprovedByUserIdAndCategoryType(
        userId: Long,
        categoryType: CategoryType,
    ): Score? = findByUserIdAndCategoryType(userId, categoryType, scoreJpaEntity.scoreStatus.eq(ScoreStatus.APPROVED))

    override fun findLatestSupersededByUserIdAndCategoryType(
        userId: Long,
        categoryType: CategoryType,
    ): Score? =
        findByUserIdAndCategoryType(
            userId,
            categoryType,
            scoreJpaEntity.scoreStatus.eq(ScoreStatus.SUPERSEDED),
            scoreJpaEntity.supersededAt.desc(),
            scoreJpaEntity.scoreId.desc(),
        )

    private fun findByUserIdAndCategoryType(
        userId: Long,
        categoryType: CategoryType,
        statusPredicate: Predicate,
        vararg orders: OrderSpecifier<*>,
    ): Score? {
        val entity =
            queryFactory
                .selectFrom(scoreJpaEntity)
                .join(scoreJpaEntity.user)
                .fetchJoin()
                .join(scoreJpaEntity.category)
                .fetchJoin()
                .leftJoin(scoreJpaEntity.evidence)
                .fetchJoin()
                .where(
                    scoreJpaEntity.user.userId.eq(userId),
                    scoreJpaEntity.category.categoryType.eq(categoryType),
                    statusPredicate,
                ).apply { if (orders.isNotEmpty()) orderBy(*orders) }
                .fetchFirst() ?: return null

        return entity.toDomain(findFilesByScoreId(entity.scoreId), findEvidenceFiles(entity))
    }

    override fun findByUserIdAndDgProjectId(
        userId: Long,
        dgProjectId: Long,
    ): Score? {
        val entity =
            queryFactory
                .selectFrom(scoreJpaEntity)
                .join(scoreJpaEntity.user)
                .fetchJoin()
                .join(scoreJpaEntity.category)
                .fetchJoin()
                .leftJoin(scoreJpaEntity.evidence)
                .fetchJoin()
                .where(
                    scoreJpaEntity.user.userId.eq(userId),
                    scoreJpaEntity.dgProjectId.eq(dgProjectId),
                ).orderBy(projectScorePriority.asc(), scoreJpaEntity.updatedAt.desc(), scoreJpaEntity.scoreId.desc())
                .fetchFirst() ?: return null

        return entity.toDomain(findFilesByScoreId(entity.scoreId), findEvidenceFiles(entity))
    }

    override fun findAllByDgProjectId(dgProjectId: Long): List<Score> {
        val entities =
            queryFactory
                .selectFrom(scoreJpaEntity)
                .join(scoreJpaEntity.user)
                .fetchJoin()
                .join(scoreJpaEntity.category)
                .fetchJoin()
                .leftJoin(scoreJpaEntity.evidence)
                .fetchJoin()
                .where(scoreJpaEntity.dgProjectId.eq(dgProjectId))
                .fetch()

        return toDomainsWithFiles(entities)
    }

    override fun findByUserIdAndProjectId(
        userId: Long,
        projectId: Long,
    ): Score? {
        val entity =
            queryFactory
                .selectFrom(scoreJpaEntity)
                .join(scoreJpaEntity.user)
                .fetchJoin()
                .join(scoreJpaEntity.category)
                .fetchJoin()
                .leftJoin(scoreJpaEntity.evidence)
                .fetchJoin()
                .where(
                    scoreJpaEntity.user.userId.eq(userId),
                    scoreJpaEntity.project.projectId.eq(projectId),
                ).fetchFirst() ?: return null

        return entity.toDomain(findFilesByScoreId(entity.scoreId), findEvidenceFiles(entity))
    }

    override fun save(score: Score): Score {
        val isNew = score.scoreId == 0L
        val user = entityManager.getReference(UserJpaEntity::class.java, score.userId)
        val category = entityManager.getReference(CategoryJpaEntity::class.java, score.category.categoryId)
        val evidence = score.evidence?.let { entityManager.getReference(EvidenceJpaEntity::class.java, it.evidenceId) }
        val project = score.projectId?.let { entityManager.getReference(ProjectJpaEntity::class.java, it) }

        // 학생 수정·재제출과 교사 심사가 모두 이 경로로 저장되므로, 여기서 버전을 올려 오래된 심사 요청을 가려낸다
        val version = if (isNew) 0L else score.version + 1
        val saved = scoreJpaRepository.save(score.copy(version = version).toEntity(user, category, evidence, project))
        if (!score.category.isAccumulated) {
            syncUniqueSlot(saved.scoreId, score, isNew)
        }
        return score.copy(
            scoreId = saved.scoreId,
            createdAt = saved.createdAt,
            updatedAt = saved.updatedAt,
            version = version,
        )
    }

    override fun deleteById(scoreId: Long) {
        releaseUniqueSlot(scoreId)
        scoreJpaRepository.deleteById(scoreId)
    }

    override fun unlinkEvidence(evidenceId: Long) {
        scoreJpaRepository.unlinkEvidence(evidenceId)
    }

    /**
     * 증빙에 연결된 점수 행을 비관적 쓰기 락으로 잠근 뒤 승인 여부를 확인한다("잠그고 확인").
     * 트랜잭션 안에서 호출해야 하며, 락은 호출한 트랜잭션이 끝날 때까지 유지된다.
     */
    override fun isEvidenceLinkedToApprovedScore(evidenceId: Long): Boolean =
        scoreJpaRepository
            .findAllByEvidenceIdForUpdate(evidenceId)
            .any { it.scoreStatus in ScoreStatus.LOCKED }

    override fun unlinkProject(projectId: Long) {
        scoreJpaRepository.unlinkProject(projectId)
    }

    /**
     * 비누적 카테고리 점수의 슬롯을 현재 심사 상태에 맞춘다.
     *
     * 신규 점수면 슬롯을 새로 점유한다. 서비스 레이어가 조회로 먼저 중복을 걸러내지만
     * (`AppendScoreSupport.findOrCreateScore`) 조회와 저장 사이의 동시 요청은 막지 못하므로,
     * 이 UNIQUE 위반이 경쟁 상태를 잡는 마지막 방어선이다. `save`가 아닌 `saveAndFlush`를 쓰는 이유는
     * 그냥 저장하면 INSERT가 커밋 시점으로 밀려 이 try 블록 밖에서 예외가 터지기 때문이다.
     *
     * 기존 점수면 승인 전환으로 슬롯 종류가 바뀌었을 때만 갱신한다.
     *
     * 새 승인에 밀려난(`SUPERSEDED`) 점수는 슬롯을 비운다. 여러 건이 쌓일 수 있고 인정 점수도 아니기 때문이다.
     * 그 점수가 다시 `APPROVED`로 복구되면 슬롯이 없으므로 새로 점유하며, 그 사이 다른 승인이 자리를 차지했다면
     * UNIQUE 위반으로 막힌다.
     */
    private fun syncUniqueSlot(
        scoreId: Long,
        score: Score,
        isNew: Boolean,
    ) {
        if (score.scoreStatus == ScoreStatus.SUPERSEDED) {
            releaseUniqueSlot(scoreId)
            return
        }
        val slotKind = ScoreSlotKind.of(score.scoreStatus)
        val slot = ScoreUniqueSlotJpaEntity(scoreId, score.userId, score.category.categoryId, slotKind)
        try {
            if (isNew) {
                scoreUniqueSlotJpaRepository.saveAndFlush(slot)
            } else {
                val updated =
                    queryFactory
                        .update(scoreUniqueSlotJpaEntity)
                        .set(scoreUniqueSlotJpaEntity.slotKind, slotKind)
                        .where(
                            scoreUniqueSlotJpaEntity.scoreId.eq(scoreId),
                            scoreUniqueSlotJpaEntity.slotKind.ne(slotKind),
                        ).execute()
                if (updated == 0L && !scoreUniqueSlotJpaRepository.existsById(scoreId)) {
                    scoreUniqueSlotJpaRepository.saveAndFlush(slot)
                }
            }
        } catch (e: DataIntegrityViolationException) {
            throw GsmcException(ErrorCode.SCORE_ALREADY_EXISTS)
        }
    }

    /**
     * 점수가 점유한 슬롯을 즉시 비운다.
     *
     * DDL의 `ON DELETE CASCADE`로도 정리되지만 그건 점수 행 DELETE가 실제로 DB에 도달한 뒤의
     * 얘기다. QueryDSL 벌크 삭제는 호출 시점에 바로 실행되므로 자리가 즉시 비워진다.
     *
     * 승인 전환에서 이게 필요하다. 밀려난 점수를 지우고 새 점수의 슬롯을 `APPROVED`로 올려야 하는데,
     * 둘 다 엔티티 조작으로 두면 Hibernate가 `INSERT → UPDATE → DELETE` 순으로 재정렬해 슬롯
     * UPDATE가 먼저 나가고, 그 시점엔 밀려난 슬롯이 아직 `APPROVED` 자리에 있어 UNIQUE 위반이 난다.
     */
    private fun releaseUniqueSlot(scoreId: Long) {
        queryFactory
            .delete(scoreUniqueSlotJpaEntity)
            .where(scoreUniqueSlotJpaEntity.scoreId.eq(scoreId))
            .execute()
    }

    /** 점수에 직접 첨부된 파일을 파일 ID 오름차순으로 조회한다. */
    private fun findFilesByScoreId(scoreId: Long): List<File> =
        queryFactory
            .selectFrom(fileJpaEntity)
            .where(fileJpaEntity.score.scoreId.eq(scoreId))
            .orderBy(fileJpaEntity.fileId.asc())
            .fetch()
            .map { it.toDomain() }

    private fun findEvidenceFiles(entity: ScoreJpaEntity): List<File> =
        entity.evidence
            ?.let { fileJpaRepository.findAllByEvidenceEvidenceId(it.evidenceId) }
            ?.map { it.toDomain() }
            .orEmpty()

    /** 점수 목록의 첨부 파일과 근거 자료 첨부 파일을 각각 한 번에 조회해 도메인 객체로 조립한다. */
    private fun toDomainsWithFiles(entities: List<ScoreJpaEntity>): List<Score> {
        if (entities.isEmpty()) return emptyList()

        val filesByScoreId =
            queryFactory
                .selectFrom(fileJpaEntity)
                .join(fileJpaEntity.score)
                .fetchJoin()
                .where(fileJpaEntity.score.scoreId.`in`(entities.map { it.scoreId }))
                .orderBy(fileJpaEntity.fileId.asc())
                .fetch()
                .groupBy({ it.score!!.scoreId }, { it.toDomain() })
        val evidenceFilesByEvidenceId = findEvidenceFilesByEvidenceId(entities)

        return entities.map { entity ->
            entity.toDomain(
                filesByScoreId[entity.scoreId].orEmpty(),
                entity.evidence?.let { evidenceFilesByEvidenceId[it.evidenceId] }.orEmpty(),
            )
        }
    }

    /** 점수 목록에 연결된 근거 자료의 첨부 파일을 한 번에 조회한다. 근거 자료가 없으면 쿼리하지 않는다. */
    private fun findEvidenceFilesByEvidenceId(entities: List<ScoreJpaEntity>): Map<Long, List<File>> {
        val evidenceIds = entities.mapNotNull { it.evidence?.evidenceId }.distinct()
        if (evidenceIds.isEmpty()) return emptyMap()

        return fileJpaRepository
            .findAllByEvidenceEvidenceIdIn(evidenceIds)
            .groupBy({ it.evidence!!.evidenceId }, { it.toDomain() })
    }
}
