@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.score.port.`in`

import team.incube.gsmc.domain.score.ScoreRanking
import team.incube.gsmc.domain.score.ScoreRankingQuery

/**
 * 반·학년 단위 학생 순위 조회 유스케이스 인터페이스입니다.
 */
interface FetchScoreRankingUseCase {
    /**
     * 조건에 맞는 학생들의 순위를 조회한다.
     *
     * @param query 순위 조회 조건
     * @return 점수 내림차순, 동점이면 이름 오름차순으로 정렬한 순위 목록. 학생이 없으면 빈 목록
     */
    fun execute(query: ScoreRankingQuery): List<ScoreRanking>
}
