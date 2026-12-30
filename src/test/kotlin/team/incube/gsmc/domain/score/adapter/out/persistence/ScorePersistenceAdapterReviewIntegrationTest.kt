package team.incube.gsmc.domain.score.adapter.out.persistence

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.mysql.MySQLContainer
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.SearchReviewScoresQuery
import team.incube.gsmc.global.config.QueryDslConfig
import java.time.LocalDateTime
import kotlin.test.assertEquals

/**
 * 교사용 심사 점수 검색 QueryDSL 쿼리를 실제 MySQL(Flyway 마이그레이션 적용)에서 검증한다 (#391).
 * 상태 조합, 이름 부분 일치, 증빙자료 left join을 거친 제출 내용 검색, 정렬과 페이지·총건수 일치를 확인한다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(ScorePersistenceAdapter::class, QueryDslConfig::class)
@Testcontainers
class ScorePersistenceAdapterReviewIntegrationTest {
    companion object {
        @Container
        @ServiceConnection
        @JvmStatic
        val mysql = MySQLContainer("mysql:8.0")
    }

    @Autowired
    private lateinit var adapter: ScorePersistenceAdapter

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private val base = LocalDateTime.of(2026, 1, 1, 0, 0)

    private var kim = 0L
    private var lee = 0L
    private var park = 0L

    @BeforeEach
    fun setUp() {
        kim = insertUser("김철수", 1, 1, 1)
        lee = insertUser("이영희", 1, 2, 1)
        park = insertUser("박민수", 2, 1, 1)
    }

    @Test
    fun `상태 조건으로 단일 상태와 혼합 상태를 조회하고 INCOMPLETE는 포함하지 않는다`() {
        val pending = insertScore(kim, "PENDING", 1)
        val approved = insertScore(kim, "APPROVED", 2)
        val rejected = insertScore(kim, "REJECTED", 3)
        insertScore(kim, "INCOMPLETE", 4)

        assertEquals(listOf(approved), findIds(query(setOf(ScoreStatus.APPROVED))))
        assertEquals(listOf(rejected), findIds(query(setOf(ScoreStatus.REJECTED))))
        assertEquals(listOf(rejected, approved), findIds(query(setOf(ScoreStatus.APPROVED, ScoreStatus.REJECTED))))
        assertEquals(listOf(rejected, approved, pending), findIds(query()))
        assertEquals(3L, adapter.countReviewBySearchCondition(query()))
    }

    @Test
    fun `학년 반 필터와 이름 부분 일치를 조합한다`() {
        val kimScore = insertScore(kim, "APPROVED", 1)
        val leeScore = insertScore(lee, "REJECTED", 2)
        val parkScore = insertScore(park, "APPROVED", 3)

        assertEquals(listOf(leeScore, kimScore), findIds(query(grade = 1)))
        assertEquals(listOf(parkScore, kimScore), findIds(query(classNumber = 1)))
        assertEquals(listOf(leeScore), findIds(query(name = "영희")))
        assertEquals(listOf(kimScore), findIds(query(grade = 1, classNumber = 1, name = "김")))
        assertEquals(emptyList(), findIds(query(grade = 2, name = "김")))
    }

    @Test
    fun `TOEIC은 신청 유형이 없는 행만, JLPT는 신청 유형으로 거른다`() {
        val toeic = insertScore(kim, "APPROVED", 1, categoryType = CategoryType.TOEIC)
        val jlpt = insertScore(kim, "REJECTED", 2, categoryType = CategoryType.TOEIC, submitted = CategoryType.JLPT)

        assertEquals(listOf(toeic), findIds(query(categoryType = CategoryType.TOEIC)))
        assertEquals(listOf(jlpt), findIds(query(categoryType = CategoryType.JLPT)))
    }

    @Test
    fun `제출 내용 검색어는 활동명과 증빙자료 제목 내용 중 하나에 포함되면 찾고 증빙자료가 없는 점수도 빠뜨리지 않는다`() {
        val byActivity = insertScore(kim, "APPROVED", 1, activityName = "교내 해커톤 대상")
        val byTitle = insertScore(lee, "REJECTED", 2, evidenceId = insertEvidence(lee, "해커톤 참가", "본문"))
        val byContent = insertScore(park, "PENDING", 3, evidenceId = insertEvidence(park, "봉사", "지역 해커톤 운영 지원"))
        insertScore(kim, "APPROVED", 4, activityName = "정보처리기능사")
        insertScore(lee, "APPROVED", 5, evidenceId = insertEvidence(lee, "독서", "책"))

        val condition = query(keyword = "해커톤")
        assertEquals(listOf(byContent, byTitle, byActivity), findIds(condition))
        assertEquals(3L, adapter.countReviewBySearchCondition(condition))
        assertEquals(listOf(byTitle), findIds(query(setOf(ScoreStatus.REJECTED), keyword = "해커톤")))
    }

    @Test
    fun `검색어의 퍼센트와 밑줄은 와일드카드가 아니라 글자로 찾는다`() {
        val literal = insertScore(kim, "APPROVED", 1, activityName = "토익 100%_달성")
        insertScore(kim, "APPROVED", 2, activityName = "토익 1000점")

        assertEquals(listOf(literal), findIds(query(keyword = "100%_")))
        assertEquals(listOf(literal), findIds(query(keyword = "%")))
    }

    @Test
    fun `updatedAt 내림차순, 같으면 scoreId 내림차순으로 정렬하고 페이지를 모으면 count와 일치한다`() {
        val oldest = insertScore(kim, "APPROVED", 1)
        val sameTimeFirst = insertScore(lee, "REJECTED", 5)
        val sameTimeSecond = insertScore(park, "PENDING", 5)
        val middle = insertScore(kim, "REJECTED", 3)
        insertScore(kim, "INCOMPLETE", 9)

        val expected = listOf(sameTimeSecond, sameTimeFirst, middle, oldest)
        assertEquals(expected, findIds(query()))

        val paged = (0..2).flatMap { findIds(query(limit = 2, page = it)) }
        assertEquals(expected, paged)
        assertEquals(paged.size.toLong(), adapter.countReviewBySearchCondition(query(limit = 2)))
    }

    private fun query(
        statuses: Set<ScoreStatus> = SearchReviewScoresQuery.REVIEW_STATUSES,
        grade: Int? = null,
        classNumber: Int? = null,
        name: String? = null,
        categoryType: CategoryType? = null,
        keyword: String? = null,
        limit: Int = 100,
        page: Int = 0,
    ) = SearchReviewScoresQuery(statuses, grade, classNumber, name, categoryType, keyword, limit, page)

    private fun findIds(query: SearchReviewScoresQuery) =
        adapter.findAllReviewBySearchCondition(query).map { it.scoreId }

    private fun insertUser(
        name: String,
        grade: Int,
        classNumber: Int,
        number: Int,
    ): Long {
        jdbc.update(
            "INSERT INTO user_tb (user_name, user_email, user_grade, user_class_number, user_number, user_role) " +
                "VALUES (?, ?, ?, ?, ?, 'STUDENT')",
            name,
            "$grade$classNumber$number@test.com",
            grade,
            classNumber,
            number,
        )
        return lastId()
    }

    private fun insertEvidence(
        userId: Long,
        title: String,
        content: String,
    ): Long {
        jdbc.update(
            "INSERT INTO evidence_tb " +
                "(user_id, evidence_title, evidence_content, is_draft, evidence_created_at, evidence_updated_at) " +
                "VALUES (?, ?, ?, FALSE, NOW(), NOW())",
            userId,
            title,
            content,
        )
        return lastId()
    }

    private fun insertScore(
        userId: Long,
        status: String,
        minutesAfterBase: Long,
        categoryType: CategoryType = CategoryType.CERTIFICATE,
        submitted: CategoryType? = null,
        activityName: String? = null,
        evidenceId: Long? = null,
    ): Long {
        val at = base.plusMinutes(minutesAfterBase)
        jdbc.update(
            "INSERT INTO score_tb " +
                "(user_id, category_id, evidence_id, score_status, submitted_category_type, activity_name, " +
                "created_at, updated_at) " +
                "SELECT ?, category_id, ?, ?, ?, ?, ?, ? FROM category_tb WHERE category_type = ?",
            userId,
            evidenceId,
            status,
            submitted?.name,
            activityName,
            at,
            at,
            categoryType.name,
        )
        return lastId()
    }

    private fun lastId(): Long = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java)!!
}
