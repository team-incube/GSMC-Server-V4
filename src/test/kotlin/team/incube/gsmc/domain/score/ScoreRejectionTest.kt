package team.incube.gsmc.domain.score

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.EvidenceType
import team.incube.gsmc.domain.category.ScoreCalculationType
import team.incube.gsmc.domain.evidence.Evidence
import team.incube.gsmc.domain.file.File
import java.time.LocalDateTime

class ScoreRejectionTest :
    BehaviorSpec({
        val now = LocalDateTime.of(2026, 12, 8, 10, 0)

        fun score(submittedCategoryType: CategoryType?) =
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
                scoreValue = 800,
                rejectionReason = null,
                dgProjectId = null,
                createdAt = now,
                updatedAt = now,
                submittedCategoryType = submittedCategoryType,
            )

        Given("반려된 점수로 반려 사례를 만들 때") {
            When("신청 당시 시험 종류가 없으면") {
                Then("카테고리 유형과 한글명을 그대로 쓰고 학생 정보는 담지 않는다") {
                    val snapshot = ScoreRejectionSnapshot(800, null, null, null, null, null, emptyList())

                    ScoreRejection.of(score(null), "사유", now) shouldBe
                        ScoreRejection(0, 7L, CategoryType.TOEIC, "토익", "어학 시험", "사유", now, snapshot)
                }
            }
            When("직접 첨부 파일과 증빙 자료 파일이 있으면") {
                Then("제출 내용과 두 파일의 메타데이터를 스냅샷에 담는다") {
                    val direct =
                        File(1L, 10L, "k1", "a.pdf", "s1", documentType = "성적표", fileDisplayName = "TOEIC_성적표.pdf")
                    val evidenceFile = File(2L, 10L, "k2", "b.png", "s2")
                    val evidence = Evidence(5L, 10L, "제목", "내용", now, now, files = listOf(evidenceFile))

                    val submitted = score(null).copy(files = listOf(direct), evidence = evidence)

                    val snapshot = ScoreRejection.of(submitted, "사유", now).snapshot

                    snapshot?.evidenceTitle shouldBe "제목"
                    snapshot?.evidenceContent shouldBe "내용"
                    snapshot?.files shouldBe
                        listOf(
                            ScoreRejectionSnapshotFile(1L, "TOEIC_성적표.pdf", "성적표"),
                            ScoreRejectionSnapshotFile(2L, "b.png", null),
                        )
                }
            }
            When("JLPT로 신청한 점수면") {
                Then("신청 당시 시험 종류를 유형과 이름으로 쓴다") {
                    val rejection = ScoreRejection.of(score(CategoryType.JLPT), "사유", now)

                    rejection.categoryType shouldBe CategoryType.JLPT
                    rejection.categoryKoreanName shouldBe "JLPT"
                }
            }
        }
    })
