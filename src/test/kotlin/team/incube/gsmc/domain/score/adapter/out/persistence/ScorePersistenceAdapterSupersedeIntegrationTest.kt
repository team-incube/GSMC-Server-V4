package team.incube.gsmc.domain.score.adapter.out.persistence

import io.mockk.mockk
import jakarta.persistence.EntityManager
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
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.service.support.ScoreReviewSupport
import team.incube.gsmc.global.config.QueryDslConfig
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 비누적 카테고리의 승인 교체·복구를 실제 MySQL(Flyway 마이그레이션 적용)에서 검증한다 (#392).
 * 각 단계 사이에 flush·clear로 영속성 컨텍스트를 비워, 서로 다른 트랜잭션에서 심사가 이어지는 상황을 흉내 낸다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(ScorePersistenceAdapter::class, QueryDslConfig::class)
@Testcontainers
class ScorePersistenceAdapterSupersedeIntegrationTest {
    companion object {
        @Container
        @ServiceConnection
        @JvmStatic
        val mysql = MySQLContainer("mysql:8.0")
    }

    @Autowired
    private lateinit var adapter: ScorePersistenceAdapter

    // 승인 교체·복구는 이력 저장·현재 사용자 조회를 쓰지 않는다
    private val support by lazy { ScoreReviewSupport(adapter, mockk(), mockk()) }

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var entityManager: EntityManager

    private var userId = 0L
    private lateinit var template: Score

    @BeforeEach
    fun setUp() {
        userId = insertUser("김철수", 1)
        val otherUserId = insertUser("이영희", 2)
        jdbc.update(
            "INSERT INTO score_tb (user_id, category_id, score_status, created_at, updated_at) " +
                "SELECT ?, category_id, 'INCOMPLETE', NOW(6), NOW(6) FROM category_tb WHERE category_type = ?",
            otherUserId,
            CategoryType.TOEIC.name,
        )
        template = adapter.findById(lastId())!!.copy(scoreId = 0L, userId = userId)
    }

    @Test
    fun `새 승인은 기존 승인을 SUPERSEDED로 보존하고 승인 취소·반려 시 역순으로 복구한다`() {
        val a = approveNew()
        val b = approveNew()
        val c = approveNew()

        assertStatus(a, ScoreStatus.SUPERSEDED)
        assertStatus(b, ScoreStatus.SUPERSEDED)
        assertEquals(c, adapter.findApprovedByUserIdAndCategoryType(userId, CategoryType.TOEIC)?.scoreId)
        assertNull(adapter.findUnapprovedByUserIdAndCategoryType(userId, CategoryType.TOEIC))

        cancel(c)
        assertStatus(c, ScoreStatus.PENDING)
        assertStatus(b, ScoreStatus.APPROVED)
        assertStatus(a, ScoreStatus.SUPERSEDED)

        // 비누적 카테고리는 미승인 신청이 1건뿐이라, B를 되돌리려면 C가 먼저 처리되어야 한다
        adapter.deleteById(c)
        flushAndClear()
        reject(b)
        assertStatus(b, ScoreStatus.REJECTED)
        assertStatus(a, ScoreStatus.APPROVED)
        assertEquals(1, approvedSlotCount())
    }

    @Test
    fun `복구로 승인된 점수와 다시 심사된 점수가 동시에 승인되지 않는다`() {
        val a = approveNew()
        val b = approveNew()
        cancel(b)

        approve(b)

        assertStatus(a, ScoreStatus.SUPERSEDED)
        assertStatus(b, ScoreStatus.APPROVED)
        assertEquals(1, approvedSlotCount())
    }

    @Test
    fun `다른 승인 점수가 자리를 차지하고 있으면 복구하지 않는다`() {
        val a = approveNew()
        val b = approveNew()
        val revoked = adapter.findById(b)!!
        adapter.save(revoked.copy(scoreStatus = ScoreStatus.PENDING))
        flushAndClear()
        approve(b)

        support.restoreSuperseded(revoked)
        flushAndClear()

        assertStatus(a, ScoreStatus.SUPERSEDED)
        assertStatus(b, ScoreStatus.APPROVED)
    }

    @Test
    fun `기존 행을 저장할 때마다 버전이 오르고 결정 시각이 보존된다`() {
        val id = adapter.save(template.copy(scoreStatus = ScoreStatus.PENDING)).scoreId
        flushAndClear()
        assertEquals(0L, adapter.findById(id)!!.version)

        val reviewedAt = LocalDateTime.of(2026, 12, 30, 10, 0)
        val pending = adapter.findById(id)!!
        val saved = adapter.save(pending.copy(scoreStatus = ScoreStatus.REJECTED, reviewedAt = reviewedAt))
        flushAndClear()

        val found = adapter.findById(id)!!
        assertEquals(1L, saved.version)
        assertEquals(1L, found.version)
        assertEquals(reviewedAt, found.reviewedAt)
    }

    /** 새 신청을 만들어 승인하고 ID를 반환한다. */
    private fun approveNew(): Long {
        val id = adapter.save(template.copy(scoreStatus = ScoreStatus.PENDING)).scoreId
        flushAndClear()
        approve(id)
        return id
    }

    private fun approve(scoreId: Long) {
        val score = adapter.findByIdForUpdate(scoreId)!!
        support.supersedeApproved(score)
        adapter.save(score.copy(scoreStatus = ScoreStatus.APPROVED))
        flushAndClear()
    }

    private fun cancel(scoreId: Long) = revoke(scoreId, ScoreStatus.PENDING)

    private fun reject(scoreId: Long) = revoke(scoreId, ScoreStatus.REJECTED)

    private fun revoke(
        scoreId: Long,
        status: ScoreStatus,
    ) {
        val score = adapter.findByIdForUpdate(scoreId)!!
        adapter.save(score.copy(scoreStatus = status))
        support.restoreSuperseded(score)
        flushAndClear()
    }

    private fun assertStatus(
        scoreId: Long,
        status: ScoreStatus,
    ) = assertEquals(status, adapter.findById(scoreId)!!.scoreStatus)

    private fun approvedSlotCount(): Int =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM score_unique_slot_tb WHERE user_id = ? AND slot_kind = 'APPROVED'",
            Int::class.java,
            userId,
        )!!

    private fun flushAndClear() {
        entityManager.flush()
        entityManager.clear()
    }

    private fun insertUser(
        name: String,
        number: Int,
    ): Long {
        jdbc.update(
            "INSERT INTO user_tb (user_name, user_email, user_grade, user_class_number, user_number, user_role) " +
                "VALUES (?, ?, 1, 1, ?, 'STUDENT')",
            name,
            "11$number@test.com",
            number,
        )
        return lastId()
    }

    private fun lastId(): Long = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java)!!
}
