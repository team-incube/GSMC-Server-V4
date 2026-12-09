package team.incube.gsmc.domain.score.service

import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreAggregator
import team.incube.gsmc.domain.score.ScoreRanking
import team.incube.gsmc.domain.score.ScoreRankingQuery
import team.incube.gsmc.domain.score.port.`in`.FetchScoreRankingUseCase
import team.incube.gsmc.domain.score.port.out.MemberPersistencePort
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.user.User
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import team.incube.gsmc.global.util.requireTeacherOrAbove

/**
 * 반·학년 단위 학생 순위 조회 유스케이스 구현 클래스입니다.
 * 교사 이상 권한만 호출할 수 있고, 승인된 점수만 반영합니다.
 * 학생 수와 무관하게 학생 조회 1회, 점수 행 조회 1회로 계산하며, 두 조회는 하나의 읽기 전용 트랜잭션에서 실행합니다.
 */
@Port(direction = PortDirection.INBOUND)
class FetchScoreRankingService(
    private val scorePersistencePort: ScorePersistencePort,
    private val memberPersistencePort: MemberPersistencePort,
    private val memberUtil: MemberUtil,
) : FetchScoreRankingUseCase {
    /**
     * @throws GsmcException 교사 이상이 아니면 [ErrorCode.FORBIDDEN], 학년·반이 범위를 벗어나면
     * [ErrorCode.INVALID_GRADE]·[ErrorCode.INVALID_CLASS_NUMBER], 해당 학년 집계에서 제외되는 카테고리면
     * [ErrorCode.INVALID_CATEGORY_TYPE]
     */
    @Transactional(readOnly = true)
    override fun execute(query: ScoreRankingQuery): List<ScoreRanking> {
        memberUtil.requireTeacherOrAbove()
        if (query.grade !in GRADE_RANGE) throw GsmcException(ErrorCode.INVALID_GRADE)
        if (query.classNumber != null && query.classNumber !in CLASS_NUMBER_RANGE) {
            throw GsmcException(ErrorCode.INVALID_CLASS_NUMBER)
        }
        val categoryType = query.categoryType?.let(::rankingCategoryTypeOf)
        if (categoryType != null && ScoreAggregator.isExcluded(categoryType, query.grade)) {
            throw GsmcException(ErrorCode.INVALID_CATEGORY_TYPE)
        }

        val students =
            if (query.classNumber == null) {
                memberPersistencePort.findAllStudentsByUserGrade(query.grade)
            } else {
                memberPersistencePort.findAllStudentsByUserGradeAndUserClassNumber(query.grade, query.classNumber)
            }
        if (students.isEmpty()) return emptyList()

        val rowsByUserId =
            scorePersistencePort
                .findCalculationRowsByUserIdIn(students.map { it.userId })
                .groupBy { it.userId }

        return students
            .map { student ->
                val rows = rowsByUserId[student.userId].orEmpty()
                val score =
                    if (categoryType == null) {
                        ScoreAggregator.totalScoreOf(rows, INCLUDE_APPROVED_ONLY, query.grade)
                    } else {
                        ScoreAggregator.categoryScoreOf(rows, categoryType, INCLUDE_APPROVED_ONLY, query.grade)
                    }
                student to score
            }.sortedWith(RANKING_ORDER)
            .mapIndexed { index, (student, score) -> ScoreRanking(rank = index + 1, member = student, score = score) }
    }

    /** JLPT·JPT는 TOEIC과 같은 카테고리 행(같은 상한)을 공유하므로 TOEIC 영역으로 묶어 순위를 매긴다. */
    private fun rankingCategoryTypeOf(categoryType: CategoryType): CategoryType =
        when (categoryType) {
            CategoryType.JLPT, CategoryType.JPT -> CategoryType.TOEIC
            else -> categoryType
        }

    private companion object {
        const val INCLUDE_APPROVED_ONLY = true
        val GRADE_RANGE = 1..3
        val CLASS_NUMBER_RANGE = 1..4

        /** 점수 내림차순, 동점이면 이름 오름차순. 이름까지 같으면 반·번호·ID 순으로 순서를 고정한다. */
        val RANKING_ORDER: Comparator<Pair<User, Int>> =
            compareByDescending<Pair<User, Int>> { it.second }
                .thenBy { it.first.userName }
                .thenBy { it.first.userClassNumber }
                .thenBy { it.first.userNumber }
                .thenBy { it.first.userId }
    }
}
