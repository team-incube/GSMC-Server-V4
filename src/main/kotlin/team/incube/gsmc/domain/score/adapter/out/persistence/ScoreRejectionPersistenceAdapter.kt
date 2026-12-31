package team.incube.gsmc.domain.score.adapter.out.persistence

import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.data.repository.findByIdOrNull
import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.ScoreRejectionSnapshot
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.QScoreRejectionJpaEntity.scoreRejectionJpaEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreRejectionJpaEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.toDomain
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.toEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.repository.ScoreRejectionJpaRepository
import team.incube.gsmc.domain.score.port.out.ScoreRejectionPersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.adapter.Adapter
import tools.jackson.databind.ObjectMapper
import java.time.LocalDate

/**
 * 점수 반려 사례의 저장·조회를 담당하는 아웃바운드 어댑터 클래스입니다. [ScoreRejectionPersistencePort]를 구현합니다.
 */
@Adapter(direction = PortDirection.OUTBOUND)
class ScoreRejectionPersistenceAdapter(
    private val scoreRejectionJpaRepository: ScoreRejectionJpaRepository,
    private val queryFactory: JPAQueryFactory,
    private val objectMapper: ObjectMapper,
) : ScoreRejectionPersistencePort {
    override fun save(rejection: ScoreRejection): ScoreRejection =
        scoreRejectionJpaRepository
            .save(rejection.toEntity(rejection.snapshot?.let { objectMapper.writeValueAsString(it) }))
            .toDomain()

    override fun findById(rejectionId: Long): ScoreRejection? =
        scoreRejectionJpaRepository.findByIdOrNull(rejectionId)?.toDomain()

    override fun updateLatestReasonByScoreId(
        scoreId: Long,
        rejectionReason: String,
    ) {
        scoreRejectionJpaRepository
            .findFirstByScoreIdOrderByRejectedAtDescRejectionIdDesc(scoreId)
            ?.rejectionReason = rejectionReason
    }

    override fun findAllBySearchCondition(query: SearchScoreRejectionsQuery): List<ScoreRejection> =
        queryFactory
            .selectFrom(scoreRejectionJpaEntity)
            .where(*conditionsOf(query).toTypedArray())
            .orderBy(scoreRejectionJpaEntity.rejectedAt.desc(), scoreRejectionJpaEntity.rejectionId.desc())
            .offset(query.page.toLong() * query.limit)
            .limit(query.limit.toLong())
            .fetch()
            .map { it.toDomain() }

    override fun countBySearchCondition(query: SearchScoreRejectionsQuery): Long =
        queryFactory
            .select(scoreRejectionJpaEntity.count())
            .from(scoreRejectionJpaEntity)
            .where(*conditionsOf(query).toTypedArray())
            .fetchOne() ?: 0L

    /** 연도는 인덱스를 탈 수 있도록 함수 대신 `[1월 1일, 다음 해 1월 1일)` 범위 조건으로 거른다. */
    private fun conditionsOf(query: SearchScoreRejectionsQuery): List<BooleanExpression> =
        listOfNotNull(
            query.year?.let {
                scoreRejectionJpaEntity.rejectedAt.goe(LocalDate.of(it, 1, 1).atStartOfDay())
            },
            query.year?.let {
                scoreRejectionJpaEntity.rejectedAt.lt(LocalDate.of(it + 1, 1, 1).atStartOfDay())
            },
            query.categoryType?.let { scoreRejectionJpaEntity.categoryType.eq(it) },
            query.keyword?.let {
                // MySQL 문자열 리터럴에서 역슬래시가 이스케이프로 해석되므로 '!'를 LIKE 이스케이프 문자로 쓴다.
                val pattern = "%" + it.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%"
                scoreRejectionJpaEntity.activityName
                    .like(pattern, '!')
                    .or(scoreRejectionJpaEntity.rejectionReason.like(pattern, '!'))
            },
        )

    private fun ScoreRejectionJpaEntity.toDomain(): ScoreRejection =
        toDomain(snapshot?.let { objectMapper.readValue(it, ScoreRejectionSnapshot::class.java) })
}
