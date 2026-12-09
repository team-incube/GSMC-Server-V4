package team.incube.gsmc.domain.file.adapter.out.persistence

import com.querydsl.core.types.dsl.BooleanExpression
import com.querydsl.jpa.impl.JPAQuery
import com.querydsl.jpa.impl.JPAQueryFactory
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.adapter.out.persistence.entity.QCategoryJpaEntity.categoryJpaEntity
import team.incube.gsmc.domain.file.EvidenceDocument
import team.incube.gsmc.domain.file.SearchEvidenceDocumentsQuery
import team.incube.gsmc.domain.file.adapter.out.persistence.entity.QFileJpaEntity.fileJpaEntity
import team.incube.gsmc.domain.file.adapter.out.persistence.entity.toDomain
import team.incube.gsmc.domain.file.port.out.EvidenceDocumentPersistencePort
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.QScoreJpaEntity.scoreJpaEntity
import team.incube.gsmc.domain.user.adapter.out.persistence.entity.QUserJpaEntity.userJpaEntity
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.adapter.Adapter

/**
 * 증빙 서류 모아보기 조회를 담당하는 아웃바운드 어댑터 클래스입니다. [EvidenceDocumentPersistencePort]를 구현합니다.
 *
 * 파일은 점수에 직접 연결되거나(`file.score`) 점수의 증빙자료에 연결되므로(`file.evidence = score.evidence`),
 * 두 경우를 하나의 ON 조건으로 점수와 조인한다. 파일은 둘 중 한쪽에만 연결되므로 결과가 중복되지 않는다.
 */
@Adapter(direction = PortDirection.OUTBOUND)
class EvidenceDocumentPersistenceAdapter(
    private val queryFactory: JPAQueryFactory,
) : EvidenceDocumentPersistencePort {
    override fun findAllBySearchCondition(query: SearchEvidenceDocumentsQuery): List<EvidenceDocument> =
        joined(
            queryFactory.select(
                fileJpaEntity,
                scoreJpaEntity.scoreId,
                scoreJpaEntity.scoreStatus,
                scoreJpaEntity.submittedCategoryType,
                categoryJpaEntity.categoryType,
                categoryJpaEntity.categoryKoreanName,
                userJpaEntity.userId,
                userJpaEntity.userName,
                userJpaEntity.userGrade,
                userJpaEntity.userClassNumber,
                userJpaEntity.userNumber,
            ),
            query,
        ).orderBy(
            userJpaEntity.userGrade.asc(),
            userJpaEntity.userClassNumber.asc(),
            userJpaEntity.userNumber.asc(),
            fileJpaEntity.fileId.desc(),
        ).offset(query.page.toLong() * query.limit)
            .limit(query.limit.toLong())
            .fetch()
            .map { row ->
                val submittedCategoryType = row.get(scoreJpaEntity.submittedCategoryType)
                EvidenceDocument(
                    file = row.get(fileJpaEntity)!!.toDomain(),
                    scoreId = row.get(scoreJpaEntity.scoreId)!!,
                    scoreStatus = row.get(scoreJpaEntity.scoreStatus)!!,
                    categoryType = submittedCategoryType ?: row.get(categoryJpaEntity.categoryType)!!,
                    categoryKoreanName =
                        submittedCategoryType?.name ?: row.get(categoryJpaEntity.categoryKoreanName)!!,
                    memberId = row.get(userJpaEntity.userId)!!,
                    name = row.get(userJpaEntity.userName)!!,
                    grade = row.get(userJpaEntity.userGrade),
                    classNumber = row.get(userJpaEntity.userClassNumber),
                    number = row.get(userJpaEntity.userNumber),
                )
            }

    override fun countBySearchCondition(query: SearchEvidenceDocumentsQuery): Long =
        joined(queryFactory.select(fileJpaEntity.count()), query).fetchOne() ?: 0L

    private fun <T> joined(
        select: JPAQuery<T>,
        query: SearchEvidenceDocumentsQuery,
    ): JPAQuery<T> =
        select
            .from(fileJpaEntity)
            .join(scoreJpaEntity)
            .on(
                fileJpaEntity.score.eq(scoreJpaEntity).or(
                    fileJpaEntity.evidence.isNotNull.and(scoreJpaEntity.evidence.eq(fileJpaEntity.evidence)),
                ),
            ).join(scoreJpaEntity.user, userJpaEntity)
            .join(scoreJpaEntity.category, categoryJpaEntity)
            .where(*conditionsOf(query).toTypedArray())

    private fun conditionsOf(query: SearchEvidenceDocumentsQuery): List<BooleanExpression> =
        listOfNotNull(
            query.grade?.let { userJpaEntity.userGrade.eq(it) },
            query.classNumber?.let { userJpaEntity.userClassNumber.eq(it) },
            query.categoryTypes
                .takeIf { it.isNotEmpty() }
                ?.map {
                    categoryCondition(
                        it,
                    )
                }?.reduce(BooleanExpression::or),
            query.documentType?.let { fileJpaEntity.documentType.eq(it) },
            query.scoreStatus?.let { scoreJpaEntity.scoreStatus.eq(it) },
        )

    /** JLPT·JPT는 TOEIC 카테고리 행에 저장되므로 신청한 시험 종류로 거르고, 나머지는 신청 종류가 따로 없는 점수만 본다. */
    private fun categoryCondition(categoryType: CategoryType): BooleanExpression =
        if (categoryType in SUBMITTED_ONLY_TYPES) {
            scoreJpaEntity.submittedCategoryType.eq(categoryType)
        } else {
            categoryJpaEntity.categoryType
                .eq(categoryType)
                .and(scoreJpaEntity.submittedCategoryType.isNull)
        }

    private companion object {
        val SUBMITTED_ONLY_TYPES = setOf(CategoryType.JLPT, CategoryType.JPT)
    }
}
