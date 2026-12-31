package team.incube.gsmc.domain.score.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.score.ReviewScoreItem
import team.incube.gsmc.domain.score.ReviewScoreSearchResult
import team.incube.gsmc.domain.score.SearchReviewScoresQuery
import team.incube.gsmc.domain.score.port.`in`.SearchReviewScoresUseCase
import team.incube.gsmc.domain.score.port.out.MemberPersistencePort
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

private const val MAX_PAGE_SIZE = 100

/**
 * 교사용 심사 점수 검색 유스케이스 구현 클래스입니다.
 * [SearchReviewScoresUseCase]를 구현하며, 교사(TEACHER) 이상만 호출을 허용합니다.
 *
 * 심사 대기 목록([FetchPendingScoresService])과 달리 승인·반려된 점수도 함께 조회해, 이미 심사한 신청을 다시 찾을 수
 * 있게 한다. 상태 조건을 비우면 심사 대상 상태([SearchReviewScoresQuery.REVIEW_STATUSES]) 전체를 조회하고,
 * 이름·검색어는 앞뒤 공백을 지운 뒤 비어 있으면 조건에서 뺀다. 정렬은 최근 수정 순이며, 수정 시각은 학생의 수정으로도
 * 바뀌므로 심사 결정 시각이 아니다. 점수 페이지를 먼저 조회한 뒤 점수 소유자를 한 번에 조회해 N+1 쿼리를 막는다.
 */
@Port(direction = PortDirection.INBOUND)
class SearchReviewScoresService(
    private val scorePersistencePort: ScorePersistencePort,
    private val memberPersistencePort: MemberPersistencePort,
    private val memberUtil: MemberUtil,
) : SearchReviewScoresUseCase {
    @Transactional(readOnly = true)
    override fun execute(query: SearchReviewScoresQuery): ReviewScoreSearchResult {
        memberUtil.requireTeacherOrAbove()
        val normalized = normalize(query)

        val scores = scorePersistencePort.findAllReviewBySearchCondition(normalized)
        val totalElements = scorePersistencePort.countReviewBySearchCondition(normalized)
        val totalPages = ((totalElements + normalized.limit - 1) / normalized.limit).toInt()
        if (scores.isEmpty()) return ReviewScoreSearchResult(emptyList(), totalElements, totalPages)

        val membersByUserId =
            memberPersistencePort.findAllByUserIdIn(scores.map { it.userId }.distinct()).associateBy { it.userId }
        val items =
            scores.map { score ->
                val member = membersByUserId[score.userId] ?: throw GsmcException(ErrorCode.USER_NOT_FOUND)
                ReviewScoreItem(
                    score = score,
                    member = member,
                    categoryType = score.submittedCategoryType ?: score.category.categoryType,
                    categoryKoreanName = score.submittedCategoryType?.name ?: score.category.categoryKoreanName,
                )
            }
        return ReviewScoreSearchResult(items, totalElements, totalPages)
    }

    /**
     * 검색 조건을 검증하고 정규화한다.
     *
     * @throws GsmcException 심사 대상이 아닌 상태가 있으면 [ErrorCode.INVALID_REVIEW_STATUS]
     * @throws GsmcException 이름·검색어가 [SearchReviewScoresQuery.MAX_TEXT_LENGTH]자를 넘으면 [ErrorCode.INVALID_SEARCH_TEXT]
     * @throws GsmcException 페이지 번호가 음수이면 [ErrorCode.INVALID_PAGE], 페이지 크기가 범위를 벗어나면 [ErrorCode.INVALID_PAGE_SIZE]
     */
    private fun normalize(query: SearchReviewScoresQuery): SearchReviewScoresQuery {
        if (query.page < 0) throw GsmcException(ErrorCode.INVALID_PAGE)
        if (query.limit !in 1..MAX_PAGE_SIZE) throw GsmcException(ErrorCode.INVALID_PAGE_SIZE)
        if (!SearchReviewScoresQuery.REVIEW_STATUSES.containsAll(query.statuses)) {
            throw GsmcException(ErrorCode.INVALID_REVIEW_STATUS)
        }
        return query.copy(
            statuses = query.statuses.ifEmpty { SearchReviewScoresQuery.REVIEW_STATUSES },
            name = normalizeText(query.name),
            keyword = normalizeText(query.keyword),
        )
    }

    private fun normalizeText(text: String?): String? {
        val trimmed = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (trimmed.length > SearchReviewScoresQuery.MAX_TEXT_LENGTH) throw GsmcException(ErrorCode.INVALID_SEARCH_TEXT)
        return trimmed
    }
}
