package team.incube.gsmc.domain.score.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.score.ScoreRejectionSearchResult
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery
import team.incube.gsmc.domain.score.port.`in`.SearchScoreRejectionsUseCase
import team.incube.gsmc.domain.score.port.out.ScoreRejectionPersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

/**
 * 점수 반려 사례 검색 유스케이스 구현 클래스입니다.
 * 교사 이상 권한만 호출할 수 있으며, 응답에는 학생 식별 정보가 없습니다.
 */
@Port(direction = PortDirection.INBOUND)
class SearchScoreRejectionsService(
    private val scoreRejectionPersistencePort: ScoreRejectionPersistencePort,
    private val memberUtil: MemberUtil,
) : SearchScoreRejectionsUseCase {
    /**
     * @throws GsmcException 교사 이상이 아니면 [ErrorCode.FORBIDDEN], 페이지 번호가 음수면 [ErrorCode.INVALID_PAGE],
     * 페이지 크기가 1~100을 벗어나면 [ErrorCode.INVALID_PAGE_SIZE]
     */
    @Transactional(readOnly = true)
    override fun execute(query: SearchScoreRejectionsQuery): ScoreRejectionSearchResult {
        memberUtil.requireTeacherOrAbove()
        if (query.page < 0) throw GsmcException(ErrorCode.INVALID_PAGE)
        if (query.limit !in 1..MAX_PAGE_SIZE) throw GsmcException(ErrorCode.INVALID_PAGE_SIZE)

        val items = scoreRejectionPersistencePort.findAllBySearchCondition(query)
        val totalElements = scoreRejectionPersistencePort.countBySearchCondition(query)
        val totalPages = ((totalElements + query.limit - 1) / query.limit).toInt()
        return ScoreRejectionSearchResult(items, totalElements, totalPages)
    }

    private companion object {
        const val MAX_PAGE_SIZE = 100
    }
}
