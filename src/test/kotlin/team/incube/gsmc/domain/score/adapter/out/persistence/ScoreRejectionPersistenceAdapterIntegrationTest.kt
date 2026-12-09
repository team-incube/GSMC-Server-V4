package team.incube.gsmc.domain.score.adapter.out.persistence

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Import
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.mysql.MySQLContainer
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery
import team.incube.gsmc.global.config.QueryDslConfig
import java.time.LocalDateTime
import kotlin.test.assertEquals

/**
 * 반려 사례 저장·검색 쿼리를 실제 MySQL(Flyway 마이그레이션 적용)에서 검증한다.
 * 연도 범위 경계, 카테고리 필터, 최근 반려 순 정렬, 최근 사례 사유 갱신을 확인한다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(ScoreRejectionPersistenceAdapter::class, QueryDslConfig::class)
@Testcontainers
class ScoreRejectionPersistenceAdapterIntegrationTest {
    companion object {
        @Container
        @ServiceConnection
        @JvmStatic
        val mysql = MySQLContainer("mysql:8.0")
    }

    @Autowired
    private lateinit var adapter: ScoreRejectionPersistenceAdapter

    @Test
    fun `연도 범위 경계와 카테고리로 거르고 최근 반려 순으로 정렬한다`() {
        val lastOf2025 = save(1L, CategoryType.AWARD, LocalDateTime.of(2025, 12, 31, 23, 59, 59))
        val firstOf2026 = save(2L, CategoryType.AWARD, LocalDateTime.of(2026, 1, 1, 0, 0))
        val volunteer2026 = save(3L, CategoryType.VOLUNTEER, LocalDateTime.of(2026, 6, 1, 9, 0))
        val lastOf2026 = save(4L, CategoryType.AWARD, LocalDateTime.of(2026, 12, 31, 23, 59, 59))

        assertEquals(listOf(lastOf2026, volunteer2026, firstOf2026), findIds(query(year = 2026)))
        assertEquals(listOf(lastOf2025), findIds(query(year = 2025)))
        assertEquals(listOf(lastOf2026, firstOf2026), findIds(query(year = 2026, categoryType = CategoryType.AWARD)))
        assertEquals(3L, adapter.countBySearchCondition(query(year = 2026)))
        assertEquals(4L, adapter.countBySearchCondition(query()))
    }

    @Test
    fun `페이지 크기와 번호만큼 잘라서 조회한다`() {
        val ids = (1L..5L).map { save(it, CategoryType.AWARD, LocalDateTime.of(2026, 3, it.toInt(), 0, 0)) }

        assertEquals(listOf(ids[4], ids[3]), findIds(query(limit = 2, page = 0)))
        assertEquals(listOf(ids[0]), findIds(query(limit = 2, page = 2)))
    }

    @Test
    fun `같은 점수의 가장 최근 반려 사례만 사유를 바꾼다`() {
        val older = save(10L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 1, 0, 0))
        val latest = save(10L, CategoryType.AWARD, LocalDateTime.of(2026, 4, 1, 0, 0))

        adapter.updateLatestReasonByScoreId(10L, "고친 사유")

        val reasons = adapter.findAllBySearchCondition(query()).associate { it.rejectionId to it.rejectionReason }
        assertEquals("고친 사유", reasons[latest])
        assertEquals("사유", reasons[older])
    }

    private fun save(
        scoreId: Long,
        categoryType: CategoryType,
        rejectedAt: LocalDateTime,
    ): Long =
        adapter
            .save(
                ScoreRejection(
                    rejectionId = 0,
                    scoreId = scoreId,
                    categoryType = categoryType,
                    categoryKoreanName = categoryType.name,
                    activityName = "활동",
                    rejectionReason = "사유",
                    rejectedAt = rejectedAt,
                ),
            ).rejectionId

    private fun query(
        year: Int? = null,
        categoryType: CategoryType? = null,
        limit: Int = 100,
        page: Int = 0,
    ) = SearchScoreRejectionsQuery(year, categoryType, limit, page)

    private fun findIds(query: SearchScoreRejectionsQuery) =
        adapter.findAllBySearchCondition(query).map { it.rejectionId }
}
