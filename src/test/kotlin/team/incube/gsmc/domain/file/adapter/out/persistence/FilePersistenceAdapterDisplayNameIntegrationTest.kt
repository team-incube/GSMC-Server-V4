package team.incube.gsmc.domain.file.adapter.out.persistence

import jakarta.persistence.EntityManager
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
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 표시용 파일명 갱신 쿼리를 실제 MySQL(Flyway 마이그레이션 적용)에서 검증한다.
 * 점수에 직접 첨부한 파일과 점수의 증빙자료 파일이 모두 갱신되고, 다른 점수의 파일은 건드리지 않는지 확인한다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(FilePersistenceAdapter::class)
@Testcontainers
class FilePersistenceAdapterDisplayNameIntegrationTest {
    companion object {
        @Container
        @ServiceConnection
        @JvmStatic
        val mysql = MySQLContainer("mysql:8.0")
    }

    @Autowired
    private lateinit var adapter: FilePersistenceAdapter

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var entityManager: EntityManager

    @Test
    fun `점수에 직접 첨부한 파일의 표시용 파일명을 만든다`() {
        val user = insertUser(2, 1, 5)
        val score = insertScore(user, "TOEIC", evidenceId = null, submittedCategoryType = null)
        val file = insertFile(user, "my score.PDF", "성적표", scoreId = score, evidenceId = null)

        adapter.refreshDisplayNamesByScoreId(score)

        assertEquals("TOEIC_성적표_2105.pdf", displayNameOf(file))
    }

    @Test
    fun `한 점수에 파일을 여러 개 연결하고 모두 표시용 파일명을 만든다`() {
        val user = insertUser(2, 1, 5)
        val score = insertScore(user, "TOEIC", evidenceId = null, submittedCategoryType = null)
        val first = insertFile(user, "score.pdf", "성적표", scoreId = score, evidenceId = null)
        val second = insertFile(user, "extra.png", null, scoreId = null, evidenceId = null)

        adapter.linkToScore(second, score)
        adapter.refreshDisplayNamesByScoreId(score)

        assertEquals("TOEIC_성적표_2105.pdf", displayNameOf(first))
        assertEquals("TOEIC_증빙_2105.png", displayNameOf(second))
        assertEquals(
            2,
            jdbc.queryForObject("SELECT COUNT(*) FROM file_tb WHERE score_id = ?", Int::class.java, score),
        )
    }

    @Test
    fun `증빙자료 파일은 증빙자료로 점수를 찾아 만들고 JLPT는 신청 유형을 카테고리 이름으로 쓴다`() {
        val user = insertUser(1, 3, 12)
        val evidence = insertEvidence(user)
        insertScore(user, "TOEIC", evidenceId = evidence, submittedCategoryType = "JLPT")
        val file = insertFile(user, "jlpt.png", null, scoreId = null, evidenceId = evidence)
        val otherScore = insertScore(user, "AWARD", evidenceId = null, submittedCategoryType = null)
        val otherFile = insertFile(user, "award.png", null, scoreId = otherScore, evidenceId = null)

        adapter.refreshDisplayNamesByEvidenceId(evidence)

        assertEquals("JLPT_증빙_1312.png", displayNameOf(file))
        assertNull(displayNameOf(otherFile))
    }

    private fun displayNameOf(fileId: Long): String? {
        entityManager.clear()
        return jdbc.queryForObject(
            "SELECT file_display_name FROM file_tb WHERE file_id = ?",
            String::class.java,
            fileId,
        )
    }

    private fun insertUser(
        grade: Int,
        classNumber: Int,
        number: Int,
    ): Long {
        jdbc.update(
            "INSERT INTO user_tb (user_name, user_email, user_grade, user_class_number, user_number, user_role) " +
                "VALUES ('학생', ?, ?, ?, ?, 'STUDENT')",
            "$grade$classNumber$number@gsm.hs.kr",
            grade,
            classNumber,
            number,
        )
        return lastId()
    }

    private fun insertEvidence(userId: Long): Long {
        jdbc.update(
            "INSERT INTO evidence_tb " +
                "(user_id, evidence_title, evidence_content, is_draft, evidence_created_at, evidence_updated_at) " +
                "VALUES (?, '제목', '내용', FALSE, NOW(), NOW())",
            userId,
        )
        return lastId()
    }

    private fun insertScore(
        userId: Long,
        categoryType: String,
        evidenceId: Long?,
        submittedCategoryType: String?,
    ): Long {
        jdbc.update(
            "INSERT INTO score_tb " +
                "(user_id, category_id, evidence_id, score_status, submitted_category_type, created_at, updated_at) " +
                "SELECT ?, category_id, ?, 'PENDING', ?, NOW(), NOW() FROM category_tb WHERE category_type = ?",
            userId,
            evidenceId,
            submittedCategoryType,
            categoryType,
        )
        return lastId()
    }

    private fun insertFile(
        userId: Long,
        originalName: String,
        documentType: String?,
        scoreId: Long?,
        evidenceId: Long?,
    ): Long {
        jdbc.update(
            "INSERT INTO file_tb " +
                "(user_id, score_id, evidence_id, file_uri, file_original_name, file_stored_name, document_type) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)",
            userId,
            scoreId,
            evidenceId,
            "file/$userId/${System.nanoTime()}",
            originalName,
            originalName,
            documentType,
        )
        return lastId()
    }

    private fun lastId(): Long = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java)!!
}
