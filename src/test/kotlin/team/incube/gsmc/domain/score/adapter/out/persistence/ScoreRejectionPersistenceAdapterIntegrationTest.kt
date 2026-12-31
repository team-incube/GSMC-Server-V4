package team.incube.gsmc.domain.score.adapter.out.persistence

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.ImportAutoConfiguration
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Import
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.mysql.MySQLContainer
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.AwardCompetitionType
import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.ScoreRejectionSnapshot
import team.incube.gsmc.domain.score.ScoreRejectionSnapshotFile
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery
import team.incube.gsmc.global.config.QueryDslConfig
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 반려 사례 저장·검색 쿼리를 실제 MySQL(Flyway 마이그레이션 적용)에서 검증한다.
 * 연도 범위 경계, 카테고리 필터, 검색어 필터, 최근 반려 순 정렬, 최근 사례 사유 갱신, 스냅샷 보존을 확인한다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(ScoreRejectionPersistenceAdapter::class, QueryDslConfig::class)
@ImportAutoConfiguration(JacksonAutoConfiguration::class)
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

    @Test
    fun `검색어를 연도·카테고리와 함께 걸고 목록과 전체 건수를 같은 조건으로 센다`() {
        val match1 = save(1L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 1, 0, 0), "교내 코딩 대회", "사유")
        val match2 = save(2L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 2, 0, 0), "활동", "대회 증빙 부족")
        val match3 = save(3L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 3, 0, 0), "전국 대회", "사유")
        save(4L, CategoryType.VOLUNTEER, LocalDateTime.of(2026, 3, 4, 0, 0), "봉사 대회", "사유")
        save(5L, CategoryType.AWARD, LocalDateTime.of(2025, 3, 4, 0, 0), "작년 대회", "사유")
        save(6L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 5, 0, 0), "무관", "사유")

        val first = query(year = 2026, categoryType = CategoryType.AWARD, limit = 2, page = 0, keyword = "대회")
        assertEquals(listOf(match3, match2), findIds(first))
        assertEquals(listOf(match1), findIds(first.copy(page = 1)))
        assertEquals(3L, adapter.countBySearchCondition(first))
    }

    @Test
    fun `검색어의 퍼센트와 밑줄은 와일드카드가 아닌 글자로 찾는다`() {
        val percent = save(1L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 1, 0, 0), "상위 10% 달성", "사유")
        val underscore = save(2L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 2, 0, 0), "a_b!c", "사유")
        save(3L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 3, 0, 0), "상위 100 달성", "사유")
        save(4L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 4, 0, 0), "axb!c", "사유")

        assertEquals(listOf(percent), findIds(query(keyword = "10%")))
        assertEquals(listOf(underscore), findIds(query(keyword = "a_b!c")))
        assertEquals(1L, adapter.countBySearchCondition(query(keyword = "_b")))
    }

    @Test
    fun `반려 시점 스냅샷을 저장하고 그대로 읽으며 스냅샷이 없는 사례는 null로 읽는다`() {
        val snapshot =
            ScoreRejectionSnapshot(
                scoreValue = 3,
                submittedCategoryType = CategoryType.JLPT,
                activityDate = LocalDate.of(2026, 4, 1),
                competitionType = AwardCompetitionType.entries.first(),
                evidenceTitle = "제목",
                evidenceContent = "내용",
                files = listOf(ScoreRejectionSnapshotFile(1L, "JLPT_성적표_2105.pdf", "성적표")),
            )
        val withSnapshot = save(1L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 1, 0, 0), snapshot = snapshot)
        val legacy = save(2L, CategoryType.AWARD, LocalDateTime.of(2026, 3, 2, 0, 0))

        assertEquals(snapshot, adapter.findById(withSnapshot)?.snapshot)
        assertNull(adapter.findById(legacy)?.snapshot)
        assertNull(adapter.findById(-1L))
    }

    private fun save(
        scoreId: Long,
        categoryType: CategoryType,
        rejectedAt: LocalDateTime,
        activityName: String = "활동",
        rejectionReason: String = "사유",
        snapshot: ScoreRejectionSnapshot? = null,
    ): Long =
        adapter
            .save(
                ScoreRejection(
                    rejectionId = 0,
                    scoreId = scoreId,
                    categoryType = categoryType,
                    categoryKoreanName = categoryType.name,
                    activityName = activityName,
                    rejectionReason = rejectionReason,
                    rejectedAt = rejectedAt,
                    snapshot = snapshot,
                ),
            ).rejectionId

    private fun query(
        year: Int? = null,
        categoryType: CategoryType? = null,
        limit: Int = 100,
        page: Int = 0,
        keyword: String? = null,
    ) = SearchScoreRejectionsQuery(year, categoryType, limit, page, keyword)

    private fun findIds(query: SearchScoreRejectionsQuery) =
        adapter.findAllBySearchCondition(query).map { it.rejectionId }
}
