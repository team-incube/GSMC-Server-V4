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
import team.incube.gsmc.domain.score.SearchPendingScoresQuery
import team.incube.gsmc.domain.score.SearchRejectedScoresQuery
import team.incube.gsmc.global.config.QueryDslConfig
import java.time.LocalDateTime
import kotlin.test.assertEquals

/**
 * 심사 대기 점수 검색 QueryDSL 쿼리를 실제 MySQL(Flyway 마이그레이션 적용)에서 검증한다 (#300).
 * 어댑터 단위 테스트는 JPAQueryFactory를 mock하므로 join·null 처리·정렬 결과는 여기서만 확인된다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(ScorePersistenceAdapter::class, QueryDslConfig::class)
@Testcontainers
class ScorePersistenceAdapterPendingIntegrationTest {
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
    fun `PENDING 상태의 점수만 조회한다`() {
        val pending = insertScore(kim, CategoryType.CERTIFICATE, "PENDING", 1)
        insertScore(kim, CategoryType.CERTIFICATE, "APPROVED", 2)
        insertScore(kim, CategoryType.CERTIFICATE, "REJECTED", 3)
        insertScore(kim, CategoryType.CERTIFICATE, "INCOMPLETE", 4)

        assertEquals(listOf(pending), findIds(query()))
        assertEquals(1L, adapter.countPendingBySearchCondition(query()))
    }

    @Test
    fun `학년 반 이름 필터를 적용한다`() {
        val kimScore = insertScore(kim, CategoryType.CERTIFICATE, "PENDING", 1)
        val leeScore = insertScore(lee, CategoryType.CERTIFICATE, "PENDING", 2)
        val parkScore = insertScore(park, CategoryType.CERTIFICATE, "PENDING", 3)

        assertEquals(listOf(leeScore, kimScore), findIds(query(grade = 1)))
        assertEquals(listOf(parkScore, kimScore), findIds(query(classNumber = 1)))
        assertEquals(listOf(kimScore), findIds(query(grade = 1, classNumber = 1)))
        assertEquals(listOf(leeScore), findIds(query(name = "이영희")))
        assertEquals(emptyList(), findIds(query(name = "이영")))
    }

    @Test
    fun `TOEIC은 신청 유형이 없는 행만, JLPT와 JPT는 신청 유형으로 거른다`() {
        val toeic = insertScore(kim, CategoryType.TOEIC, "PENDING", 1)
        val jlpt = insertScore(kim, CategoryType.TOEIC, "PENDING", 2, submittedCategoryType = CategoryType.JLPT)
        val jpt = insertScore(kim, CategoryType.TOEIC, "PENDING", 3, submittedCategoryType = CategoryType.JPT)
        val certificate = insertScore(kim, CategoryType.CERTIFICATE, "PENDING", 4)

        assertEquals(listOf(toeic), findIds(query(categoryType = CategoryType.TOEIC)))
        assertEquals(listOf(jlpt), findIds(query(categoryType = CategoryType.JLPT)))
        assertEquals(listOf(jpt), findIds(query(categoryType = CategoryType.JPT)))
        assertEquals(listOf(certificate), findIds(query(categoryType = CategoryType.CERTIFICATE)))
        assertEquals(1L, adapter.countPendingBySearchCondition(query(categoryType = CategoryType.TOEIC)))
    }

    @Test
    fun `updatedAt 내림차순, 같으면 scoreId 내림차순으로 정렬한다`() {
        val oldest = insertScore(kim, CategoryType.CERTIFICATE, "PENDING", 1)
        val sameTimeFirst = insertScore(lee, CategoryType.CERTIFICATE, "PENDING", 5)
        val sameTimeSecond = insertScore(park, CategoryType.CERTIFICATE, "PENDING", 5)
        val middle = insertScore(kim, CategoryType.CERTIFICATE, "PENDING", 3)

        assertEquals(listOf(sameTimeSecond, sameTimeFirst, middle, oldest), findIds(query()))
    }

    @Test
    fun `페이지 목록을 모으면 count와 일치한다`() {
        val ids = (1..5).map { insertScore(kim, CategoryType.CERTIFICATE, "PENDING", it.toLong()) }
        insertScore(kim, CategoryType.CERTIFICATE, "APPROVED", 9)
        insertScore(park, CategoryType.CERTIFICATE, "PENDING", 9)

        val condition = query(grade = 1, limit = 2)
        val paged = (0..2).flatMap { findIds(condition.copy(page = it)) }

        assertEquals(ids.reversed(), paged)
        assertEquals(paged.size.toLong(), adapter.countPendingBySearchCondition(condition))
    }

    @Test
    fun `반려 사례는 REJECTED만, 연도 경계와 영역 조건으로 거른다`() {
        val lastYear = insertScore(kim, CategoryType.CERTIFICATE, "REJECTED", -1)
        val thisYear = insertScore(lee, CategoryType.CERTIFICATE, "REJECTED", 0)
        val jlpt = insertScore(park, CategoryType.TOEIC, "REJECTED", 2, submittedCategoryType = CategoryType.JLPT)
        insertScore(kim, CategoryType.CERTIFICATE, "PENDING", 3)

        fun rejected(
            year: Int?,
            categoryType: CategoryType? = null,
        ) = SearchRejectedScoresQuery(year, categoryType, 100, 0)

        fun ids(query: SearchRejectedScoresQuery) = adapter.findAllRejectedBySearchCondition(query).map { it.scoreId }

        assertEquals(listOf(jlpt, thisYear, lastYear), ids(rejected(null)))
        assertEquals(listOf(jlpt, thisYear), ids(rejected(2026)))
        assertEquals(listOf(lastYear), ids(rejected(2025)))
        assertEquals(listOf(jlpt), ids(rejected(2026, CategoryType.JLPT)))
        assertEquals(emptyList(), ids(rejected(2026, CategoryType.TOEIC)))
        assertEquals(2L, adapter.countRejectedBySearchCondition(rejected(2026)))
    }

    private fun query(
        grade: Int? = null,
        classNumber: Int? = null,
        name: String? = null,
        categoryType: CategoryType? = null,
        limit: Int = 100,
    ) = SearchPendingScoresQuery(grade, classNumber, name, categoryType, limit, 0)

    private fun findIds(query: SearchPendingScoresQuery) =
        adapter.findAllPendingBySearchCondition(query).map { it.scoreId }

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

    private fun insertScore(
        userId: Long,
        categoryType: CategoryType,
        status: String,
        minutesAfterBase: Long,
        submittedCategoryType: CategoryType? = null,
    ): Long {
        val at = base.plusMinutes(minutesAfterBase)
        jdbc.update(
            "INSERT INTO score_tb " +
                "(user_id, category_id, score_status, submitted_category_type, created_at, updated_at) " +
                "SELECT ?, category_id, ?, ?, ?, ? FROM category_tb WHERE category_type = ?",
            userId,
            status,
            submittedCategoryType?.name,
            at,
            at,
            categoryType.name,
        )
        return lastId()
    }

    private fun lastId(): Long = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java)!!
}
