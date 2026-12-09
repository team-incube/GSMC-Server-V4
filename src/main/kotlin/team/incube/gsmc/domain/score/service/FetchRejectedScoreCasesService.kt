package team.incube.gsmc.domain.score.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.score.RejectedScoreCase
import team.incube.gsmc.domain.score.RejectedScoreCaseSearchResult
import team.incube.gsmc.domain.score.SearchRejectedScoresQuery
import team.incube.gsmc.domain.score.port.`in`.FetchRejectedScoreCasesUseCase
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

private const val MAX_PAGE_SIZE = 100

/**
 * 반려 사례 조회 유스케이스 구현 클래스입니다.
 * [FetchRejectedScoreCasesUseCase]를 구현하며, 교사(TEACHER) 이상만 호출을 허용합니다.
 * 응답에는 학생 식별 정보(이름, 학번, 사용자 ID)를 담지 않습니다.
 */
@Port(direction = PortDirection.INBOUND)
class FetchRejectedScoreCasesService(
    private val scorePersistencePort: ScorePersistencePort,
    private val memberUtil: MemberUtil,
) : FetchRejectedScoreCasesUseCase {
    @Transactional(readOnly = true)
    override fun execute(query: SearchRejectedScoresQuery): RejectedScoreCaseSearchResult {
        memberUtil.requireTeacherOrAbove()
        if (query.page < 0) throw GsmcException(ErrorCode.INVALID_PAGE)
        if (query.limit !in 1..MAX_PAGE_SIZE) throw GsmcException(ErrorCode.INVALID_PAGE_SIZE)

        val scores = scorePersistencePort.findAllRejectedBySearchCondition(query)
        val totalElements = scorePersistencePort.countRejectedBySearchCondition(query)
        val totalPages = ((totalElements + query.limit - 1) / query.limit).toInt()
        val items =
            scores.map { score ->
                RejectedScoreCase(
                    scoreId = score.scoreId,
                    categoryType = score.submittedCategoryType ?: score.category.categoryType,
                    categoryKoreanName = score.submittedCategoryType?.name ?: score.category.categoryKoreanName,
                    activityName = score.activityName,
                    rejectionReason = score.rejectionReason.orEmpty(),
                    rejectedAt = score.updatedAt,
                )
            }
        return RejectedScoreCaseSearchResult(items, totalElements, totalPages)
    }
}
