@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.score.port.`in`

import team.incube.gsmc.domain.score.ReviewScoreSearchResult
import team.incube.gsmc.domain.score.SearchReviewScoresQuery

/**
 * 교사용 심사 점수 검색 유스케이스 인터페이스입니다.
 */
interface SearchReviewScoresUseCase {
    /**
     * 심사 대기·승인·반려 점수를 점수 소유자 정보와 함께 최근 수정 순으로 페이지 단위로 조회한다.
     * 교사(TEACHER) 이상만 호출할 수 있다.
     *
     * @param query 검색 조건과 페이지 정보
     * @return 점수 목록과 전체 개수, 전체 페이지 수
     * @throws team.incube.gsmc.global.exception.GsmcException 권한이 없으면 [team.incube.gsmc.global.exception.ErrorCode.FORBIDDEN],
     * 상태 조건에 심사 대상이 아닌 상태가 있으면 [team.incube.gsmc.global.exception.ErrorCode.INVALID_REVIEW_STATUS],
     * 이름·검색어가 너무 길면 [team.incube.gsmc.global.exception.ErrorCode.INVALID_SEARCH_TEXT],
     * 페이지 번호가 음수이면 [team.incube.gsmc.global.exception.ErrorCode.INVALID_PAGE],
     * 페이지 크기가 범위를 벗어나면 [team.incube.gsmc.global.exception.ErrorCode.INVALID_PAGE_SIZE]
     */
    fun execute(query: SearchReviewScoresQuery): ReviewScoreSearchResult
}
