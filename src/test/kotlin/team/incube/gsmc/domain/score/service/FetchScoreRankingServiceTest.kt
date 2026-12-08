package team.incube.gsmc.domain.score.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.transaction.annotation.Transactional
import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.EvidenceType
import team.incube.gsmc.domain.category.ScoreCalculationType
import team.incube.gsmc.domain.score.ScoreCalculationRow
import team.incube.gsmc.domain.score.ScoreRankingQuery
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.port.out.MemberPersistencePort
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.user.User
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDateTime

class FetchScoreRankingServiceTest :
    BehaviorSpec({
        val scorePersistencePort = mockk<ScorePersistencePort>()
        val memberPersistencePort = mockk<MemberPersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service = FetchScoreRankingService(scorePersistencePort, memberPersistencePort, memberUtil)

        beforeEach {
            clearAllMocks()
            every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
        }

        fun categoryOf(categoryType: CategoryType) =
            Category(
                categoryId = categoryType.ordinal.toLong(),
                weight = 1,
                categoryEnglishName = categoryType.name,
                categoryKoreanName = "테스트카테고리",
                categoryMaximumValue = 10,
                isAccumulated = true,
                evidenceType = EvidenceType.UNREQUIRED,
                categoryType = categoryType,
                calculationType = ScoreCalculationType.COUNT_BASED,
            )

        fun rowOf(
            userId: Long,
            categoryType: CategoryType,
            status: ScoreStatus = ScoreStatus.APPROVED,
        ) = ScoreCalculationRow(
            userId = userId,
            category = categoryOf(categoryType),
            scoreStatus = status,
            scoreValue = null,
            updatedAt = LocalDateTime.now(),
        )

        fun studentOf(
            userId: Long,
            name: String,
            classNumber: Int = 1,
        ) = User(
            userId = userId,
            userName = name,
            userEmail = "student$userId@gsm.hs.kr",
            userGrade = 2,
            userClassNumber = classNumber,
            userNumber = userId.toInt(),
            userRole = UserRole.STUDENT,
        )

        Given("교사가 반 총점 순위를 조회할 때") {
            When("동점인 학생이 있으면") {
                Then("점수 내림차순, 동점이면 이름 오름차순으로 1부터 차례로 순위를 매기고 승인된 점수만 반영한다") {
                    every { memberPersistencePort.findAllStudentsByUserGradeAndUserClassNumber(2, 1) } returns
                        listOf(studentOf(1L, "다현"), studentOf(2L, "가윤"), studentOf(3L, "나래"), studentOf(4L, "라온"))
                    every { scorePersistencePort.findCalculationRowsByUserIdIn(listOf(1L, 2L, 3L, 4L)) } returns
                        listOf(
                            rowOf(1L, CategoryType.AWARD),
                            rowOf(2L, CategoryType.AWARD),
                            rowOf(3L, CategoryType.AWARD),
                            rowOf(3L, CategoryType.VOLUNTEER),
                            rowOf(4L, CategoryType.AWARD, ScoreStatus.PENDING),
                        )

                    val result = service.execute(ScoreRankingQuery(grade = 2, classNumber = 1, categoryType = null))

                    result.map { Triple(it.rank, it.member.userName, it.score) } shouldBe
                        listOf(
                            Triple(1, "나래", 2),
                            Triple(2, "가윤", 1),
                            Triple(3, "다현", 1),
                            Triple(4, "라온", 0),
                        )
                    verify(exactly = 1) { scorePersistencePort.findCalculationRowsByUserIdIn(any()) }
                }
            }
        }

        Given("교사가 학년 영역별 순위를 조회할 때") {
            When("카테고리 유형을 지정하면") {
                Then("학년 전체 학생을 해당 영역 인정 점수로 정렬한다") {
                    every { memberPersistencePort.findAllStudentsByUserGrade(2) } returns
                        listOf(studentOf(1L, "가윤", 1), studentOf(2L, "나래", 3))
                    every { scorePersistencePort.findCalculationRowsByUserIdIn(listOf(1L, 2L)) } returns
                        listOf(
                            rowOf(1L, CategoryType.AWARD),
                            rowOf(1L, CategoryType.AWARD),
                            rowOf(2L, CategoryType.VOLUNTEER),
                            rowOf(2L, CategoryType.VOLUNTEER),
                            rowOf(2L, CategoryType.VOLUNTEER),
                        )

                    val result =
                        service.execute(
                            ScoreRankingQuery(grade = 2, classNumber = null, categoryType = CategoryType.VOLUNTEER),
                        )

                    result.map { it.member.userId to it.score } shouldBe listOf(2L to 3, 1L to 0)
                }
            }
            When("해당 학년 집계에서 제외되는 카테고리를 지정하면") {
                Then("INVALID_CATEGORY_TYPE 예외가 발생한다") {
                    shouldThrow<GsmcException> {
                        service.execute(ScoreRankingQuery(2, null, CategoryType.NEWRROW_SCHOOL))
                    }.errorCode shouldBe ErrorCode.INVALID_CATEGORY_TYPE
                    shouldThrow<GsmcException> {
                        service.execute(ScoreRankingQuery(1, null, CategoryType.TOEIC_ACADEMY))
                    }.errorCode shouldBe ErrorCode.INVALID_CATEGORY_TYPE
                }
            }
            When("JLPT를 지정하면") {
                Then("같은 카테고리 행을 쓰는 TOEIC 영역 점수로 계산한다") {
                    every { memberPersistencePort.findAllStudentsByUserGrade(2) } returns listOf(studentOf(1L, "가윤"))
                    every { scorePersistencePort.findCalculationRowsByUserIdIn(listOf(1L)) } returns
                        listOf(rowOf(1L, CategoryType.TOEIC).copy(scoreValue = 800))

                    val result = service.execute(ScoreRankingQuery(2, null, CategoryType.JLPT))
                    val toeic = service.execute(ScoreRankingQuery(2, null, CategoryType.TOEIC))

                    result.single().score shouldBe toeic.single().score
                }
            }
        }

        Given("조회 대상 학생이 없으면") {
            When("순위를 조회하면") {
                Then("점수를 조회하지 않고 빈 목록을 반환한다") {
                    every { memberPersistencePort.findAllStudentsByUserGradeAndUserClassNumber(3, 4) } returns
                        emptyList()

                    service.execute(ScoreRankingQuery(3, 4, null)).shouldBeEmpty()
                    verify(exactly = 0) { scorePersistencePort.findCalculationRowsByUserIdIn(any()) }
                }
            }
        }

        Given("잘못된 조건으로") {
            When("학년이나 반이 범위를 벗어나면") {
                Then("INVALID_GRADE, INVALID_CLASS_NUMBER 예외가 발생한다") {
                    shouldThrow<GsmcException> { service.execute(ScoreRankingQuery(4, null, null)) }
                        .errorCode shouldBe ErrorCode.INVALID_GRADE
                    shouldThrow<GsmcException> { service.execute(ScoreRankingQuery(1, 5, null)) }
                        .errorCode shouldBe ErrorCode.INVALID_CLASS_NUMBER
                }
            }
        }

        Given("순위 조회 메서드는") {
            When("학생 목록과 점수 행을 따로 조회하므로") {
                Then("같은 시점의 데이터로 계산하도록 읽기 전용 트랜잭션이 적용되어 있다") {
                    FetchScoreRankingService::class.java
                        .getMethod("execute", ScoreRankingQuery::class.java)
                        .getAnnotation(Transactional::class.java)
                        ?.readOnly shouldBe true
                }
            }
        }

        Given("학생이") {
            When("순위를 조회하면") {
                Then("FORBIDDEN 예외가 발생하고 학생을 조회하지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT

                    shouldThrow<GsmcException> { service.execute(ScoreRankingQuery(1, 1, null)) }
                        .errorCode shouldBe ErrorCode.FORBIDDEN
                    verify(
                        exactly = 0,
                    ) { memberPersistencePort.findAllStudentsByUserGradeAndUserClassNumber(any(), any()) }
                }
            }
        }
    })
