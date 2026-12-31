package team.incube.gsmc.domain.score.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.EvidenceType
import team.incube.gsmc.domain.category.ScoreCalculationType
import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.file.port.out.FilePersistencePort
import team.incube.gsmc.domain.member.port.out.MemberPersistencePort
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.ScoreRejectionSnapshot
import team.incube.gsmc.domain.score.ScoreRejectionSnapshotFile
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.score.port.out.ScoreRejectionPersistencePort
import team.incube.gsmc.domain.user.User
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDateTime

class FetchScoreRejectionServiceTest :
    BehaviorSpec({
        val scoreRejectionPersistencePort = mockk<ScoreRejectionPersistencePort>()
        val scorePersistencePort = mockk<ScorePersistencePort>()
        val filePersistencePort = mockk<FilePersistencePort>()
        val memberPersistencePort = mockk<MemberPersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service =
            FetchScoreRejectionService(
                scoreRejectionPersistencePort,
                scorePersistencePort,
                filePersistencePort,
                memberPersistencePort,
                memberUtil,
            )

        val now = LocalDateTime.of(2026, 5, 1, 10, 0)
        val keptFile = ScoreRejectionSnapshotFile(1L, "TOEIC_성적표_2105.pdf", "성적표")
        val deletedFile = ScoreRejectionSnapshotFile(2L, "TOEIC_증빙_2105.png", null)
        val rejection =
            ScoreRejection(
                rejectionId = 3L,
                scoreId = 7L,
                categoryType = CategoryType.TOEIC,
                categoryKoreanName = "토익",
                activityName = "어학 시험",
                rejectionReason = "증빙 부족",
                rejectedAt = now,
                snapshot = ScoreRejectionSnapshot(800, null, null, null, null, null, listOf(keptFile, deletedFile)),
            )
        val currentFile = File(1L, 10L, "key", "a.pdf", "stored", documentType = "성적표")
        val student = User(10L, "김학생", "s@gsm.hs.kr", 2, 1, 5, UserRole.STUDENT)
        val resubmitted =
            Score(
                scoreId = 7L,
                userId = 10L,
                category =
                    Category(
                        categoryId = 3L,
                        weight = 1,
                        categoryEnglishName = "TOEIC",
                        categoryKoreanName = "토익",
                        categoryMaximumValue = 10,
                        isAccumulated = false,
                        evidenceType = EvidenceType.FILE,
                        categoryType = CategoryType.TOEIC,
                        calculationType = ScoreCalculationType.SCORE_BASED,
                    ),
                evidence = null,
                files = emptyList(),
                scoreStatus = ScoreStatus.PENDING,
                activityName = "어학 시험",
                scoreValue = 900,
                rejectionReason = null,
                dgProjectId = null,
                createdAt = now,
                updatedAt = now,
            )

        beforeEach {
            clearAllMocks()
            every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
        }

        Given("교사가 반려 사례 상세를 조회할 때") {
            When("일부 파일이 삭제되고 점수가 재제출되었으면") {
                Then("남은 파일만 연결하고 현재 점수 상태와 학생을 당시 기록과 따로 반환한다") {
                    every { scoreRejectionPersistencePort.findById(3L) } returns rejection
                    every { filePersistencePort.findAllByIdIn(listOf(1L, 2L)) } returns listOf(currentFile)
                    every { scorePersistencePort.findById(7L) } returns resubmitted
                    every { memberPersistencePort.findByMemberId(10L) } returns student

                    val result = service.execute(3L)

                    result.files shouldBe listOf(keptFile to currentFile, deletedFile to null)
                    result.currentScore?.scoreStatus shouldBe ScoreStatus.PENDING
                    result.rejection.snapshot?.scoreValue shouldBe 800
                    result.student shouldBe student
                }
            }
            When("스냅샷이 없는 과거 사례이고 원본 점수가 삭제되었으면") {
                Then("파일 조회 없이 빈 파일 목록과 null 현재 상태를 반환한다") {
                    every { scoreRejectionPersistencePort.findById(3L) } returns rejection.copy(snapshot = null)
                    every { scorePersistencePort.findById(7L) } returns null

                    val result = service.execute(3L)

                    result.files shouldBe emptyList()
                    result.currentScore shouldBe null
                    result.student shouldBe null
                    verify(exactly = 0) { filePersistencePort.findAllByIdIn(any()) }
                }
            }
            When("반려 사례가 없으면") {
                Then("SCORE_REJECTION_NOT_FOUND 예외가 발생한다") {
                    every { scoreRejectionPersistencePort.findById(3L) } returns null

                    shouldThrow<GsmcException> { service.execute(3L) }
                        .errorCode shouldBe ErrorCode.SCORE_REJECTION_NOT_FOUND
                }
            }
        }

        Given("학생이") {
            When("반려 사례 상세를 조회하면") {
                Then("FORBIDDEN 예외가 발생하고 조회하지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT

                    shouldThrow<GsmcException> { service.execute(3L) }.errorCode shouldBe ErrorCode.FORBIDDEN
                    verify(exactly = 0) { scoreRejectionPersistencePort.findById(any()) }
                }
            }
        }
    })
