@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.score.port.`in`

import team.incube.gsmc.domain.score.ScoreRejectionSearchResult
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery

/**
 * 점수 반려 사례 검색 유스케이스 인터페이스입니다.
 */
interface SearchScoreRejectionsUseCase {
    /**
     * 연도·카테고리·검색어 조건으로 반려 사례를 최근 반려 순으로 페이지 단위 조회한다.
     *
     * @param query 검색 조건
     * @return 반려 사례 페이지
     */
    fun execute(query: SearchScoreRejectionsQuery): ScoreRejectionSearchResult
}
