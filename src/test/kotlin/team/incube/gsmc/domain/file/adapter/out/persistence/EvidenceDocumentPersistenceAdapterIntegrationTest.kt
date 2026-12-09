package team.incube.gsmc.domain.file.adapter.out.persistence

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
import team.incube.gsmc.domain.file.SearchEvidenceDocumentsQuery
import team.incube.gsmc.global.config.QueryDslConfig
import kotlin.test.assertEquals

/**
 * 증빙 서류 모아보기 쿼리를 실제 MySQL(Flyway 마이그레이션 적용)에서 검증한다.
 * 점수 직접 첨부 파일과 증빙자료 첨부 파일이 모두 조회되고, 미연결 파일은 빠지며, 필터와 정렬이 맞는지 확인한다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(EvidenceDocumentPersistenceAdapter::class, QueryDslConfig::class)
@Testcontainers
class EvidenceDocumentPersistenceAdapterIntegrationTest {
    companion object {
        @Container
        @ServiceConnection
        @JvmStatic
        val mysql = MySQLContainer("mysql:8.0")
    }

    @Autowired
    private lateinit var adapter: EvidenceDocumentPersistenceAdapter

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `점수 직접 첨부 파일과 증빙자료 첨부 파일을 학년·반·번호 순으로 조회하고 미연결 파일은 뺀다`() {
        val late = insertUser("나중", 2, 1, 7)
        val early = insertUser("먼저", 2, 1, 3)
        val toeic = insertScore(late, "TOEIC", evidenceId = null, submittedCategoryType = null)
        val direct = insertFile(late, "toeic.pdf", "성적표", scoreId = toeic, evidenceId = null)
        val evidence = insertEvidence(early)
        val award = insertScore(early, "AWARD", evidenceId = evidence, submittedCategoryType = null)
        val viaEvidence = insertFile(early, "award.png", null, scoreId = null, evidenceId = evidence)
        insertFile(early, "loose.png", null, scoreId = null, evidenceId = null)

        val query = SearchEvidenceDocumentsQuery(grade = 2, classNumber = 1)
        val result = adapter.findAllBySearchCondition(query)

        assertEquals(listOf(viaEvidence, direct), result.map { it.file.fileId })
        assertEquals(listOf(award, toeic), result.map { it.scoreId })
        assertEquals(listOf("먼저", "나중"), result.map { it.name })
        assertEquals(2L, adapter.countBySearchCondition(query))
    }

    @Test
    fun `카테고리는 JLPT를 신청 종류로 거르고 TOEIC에서는 JLPT를 빼며 서류 종류로도 거른다`() {
        val user = insertUser("학생", 3, 4, 1)
        val toeic = insertScore(user, "TOEIC", evidenceId = null, submittedCategoryType = null)
        val toeicFile = insertFile(user, "toeic.pdf", "성적표", scoreId = toeic, evidenceId = null)
        val jlpt = insertScore(user, "TOEIC", evidenceId = null, submittedCategoryType = "JLPT")
        val jlptFile = insertFile(user, "jlpt.pdf", "성적 확인서", scoreId = jlpt, evidenceId = null)

        val jlptResult =
            adapter.findAllBySearchCondition(
                SearchEvidenceDocumentsQuery(categoryTypes = setOf(CategoryType.JLPT)),
            )
        val toeicResult =
            adapter.findAllBySearchCondition(
                SearchEvidenceDocumentsQuery(categoryTypes = setOf(CategoryType.TOEIC)),
            )
        val byDocument = adapter.findAllBySearchCondition(SearchEvidenceDocumentsQuery(documentType = "성적표"))

        assertEquals(listOf(jlptFile), jlptResult.map { it.file.fileId })
        assertEquals(CategoryType.JLPT, jlptResult.single().categoryType)
        assertEquals(listOf(toeicFile), toeicResult.map { it.file.fileId })
        assertEquals(listOf(toeicFile), byDocument.map { it.file.fileId })

        val certified =
            adapter.findAllBySearchCondition(
                SearchEvidenceDocumentsQuery(
                    categoryTypes = setOf(CategoryType.TOEIC, CategoryType.JLPT, CategoryType.JPT),
                ),
            )
        assertEquals(setOf(toeicFile, jlptFile), certified.map { it.file.fileId }.toSet())
        assertEquals(
            2L,
            adapter.countBySearchCondition(
                SearchEvidenceDocumentsQuery(categoryTypes = setOf(CategoryType.TOEIC, CategoryType.JLPT)),
            ),
        )
    }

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
