package team.incube.gsmc.domain.file.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.file.EvidenceDocument
import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.file.SearchEvidenceDocumentsQuery
import team.incube.gsmc.domain.file.port.out.EvidenceDocumentPersistencePort
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil

class SearchEvidenceDocumentsServiceTest :
    BehaviorSpec({
        val evidenceDocumentPersistencePort = mockk<EvidenceDocumentPersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service = SearchEvidenceDocumentsService(evidenceDocumentPersistencePort, memberUtil)
        val document =
            EvidenceDocument(
                file = File(1L, 2L, "key-1", "a.pdf", "a.pdf", scoreId = 3L, documentType = "성적표"),
                scoreId = 3L,
                scoreStatus = ScoreStatus.APPROVED,
                categoryType = CategoryType.TOEIC,
                categoryKoreanName = "TOEIC",
                memberId = 2L,
                name = "학생",
                grade = 2,
                classNumber = 1,
                number = 5,
            )

        beforeEach {
            clearAllMocks()
            every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
        }

        Given("교사가 서류를 검색할 때") {
            When("서류 종류 앞뒤에 공백이 있으면") {
                Then("공백을 지운 조건으로 조회하고 전체 페이지 수를 계산한다") {
                    val query = SearchEvidenceDocumentsQuery(grade = 2, documentType = " 성적표 ", limit = 2)
                    val normalized = query.copy(documentType = "성적표")
                    every { evidenceDocumentPersistencePort.findAllBySearchCondition(normalized) } returns
                        listOf(document)
                    every { evidenceDocumentPersistencePort.countBySearchCondition(normalized) } returns 3L

                    val result = service.execute(query)

                    result.items shouldBe listOf(document)
                    result.totalElements shouldBe 3L
                    result.totalPages shouldBe 2
                }
            }
            When("서류 종류가 공백뿐이면") {
                Then("서류 종류 조건을 빼고 조회한다") {
                    val normalized = SearchEvidenceDocumentsQuery(documentType = null)
                    every { evidenceDocumentPersistencePort.findAllBySearchCondition(normalized) } returns emptyList()
                    every { evidenceDocumentPersistencePort.countBySearchCondition(normalized) } returns 0L

                    service.execute(SearchEvidenceDocumentsQuery(documentType = "  ")).totalPages shouldBe 0
                    verify(exactly = 1) { evidenceDocumentPersistencePort.findAllBySearchCondition(normalized) }
                }
            }
        }

        Given("잘못된 요청일 때") {
            When("학생이 호출하면") {
                Then("FORBIDDEN을 던진다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT

                    shouldThrow<GsmcException> { service.execute(SearchEvidenceDocumentsQuery()) }
                        .errorCode shouldBe ErrorCode.FORBIDDEN
                }
            }
            When("검색 조건이 범위를 벗어나면") {
                Then("조건별 에러 코드를 던진다") {
                    listOf(
                        SearchEvidenceDocumentsQuery(grade = 4) to ErrorCode.INVALID_GRADE,
                        SearchEvidenceDocumentsQuery(classNumber = 0) to ErrorCode.INVALID_CLASS_NUMBER,
                        SearchEvidenceDocumentsQuery(page = -1) to ErrorCode.INVALID_PAGE,
                        SearchEvidenceDocumentsQuery(limit = 101) to ErrorCode.INVALID_PAGE_SIZE,
                    ).forEach { (query, errorCode) ->
                        shouldThrow<GsmcException> { service.execute(query) }.errorCode shouldBe errorCode
                    }
                }
            }
        }
    })
