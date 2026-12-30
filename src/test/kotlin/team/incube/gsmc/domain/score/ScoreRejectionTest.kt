package team.incube.gsmc.domain.score

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.EvidenceType
import team.incube.gsmc.domain.category.ScoreCalculationType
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
                    ScoreRejection.of(score(null), "사유", now) shouldBe
                        ScoreRejection(0, 7L, CategoryType.TOEIC, "토익", "어학 시험", "사유", now)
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
