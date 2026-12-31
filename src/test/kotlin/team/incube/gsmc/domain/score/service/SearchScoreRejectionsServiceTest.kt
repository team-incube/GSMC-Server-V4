package team.incube.gsmc.domain.score.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery
import team.incube.gsmc.domain.score.port.out.ScoreRejectionPersistencePort
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDateTime

class SearchScoreRejectionsServiceTest :
    BehaviorSpec({
        val scoreRejectionPersistencePort = mockk<ScoreRejectionPersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service = SearchScoreRejectionsService(scoreRejectionPersistencePort, memberUtil)

        beforeEach {
            clearAllMocks()
            every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
        }

        fun rejection(id: Long) =
            ScoreRejection(
                rejectionId = id,
                scoreId = id,
                categoryType = CategoryType.AWARD,
                categoryKoreanName = "수상경력",
                activityName = "교내 대회",
                rejectionReason = "증빙 부족",
                rejectedAt = LocalDateTime.of(2026, 5, 1, 10, 0),
            )

        Given("교사가 반려 사례를 조회할 때") {
            When("조건에 맞는 사례가 있으면") {
                Then("현재 페이지 목록과 전체 건수, 전체 페이지 수를 반환한다") {
                    val query = SearchScoreRejectionsQuery(2026, CategoryType.AWARD, 2, 0)
                    every { scoreRejectionPersistencePort.findAllBySearchCondition(query) } returns
                        listOf(rejection(1L), rejection(2L))
                    every { scoreRejectionPersistencePort.countBySearchCondition(query) } returns 5L

                    val result = service.execute(query)

                    result.items.map { it.rejectionId } shouldBe listOf(1L, 2L)
                    result.totalElements shouldBe 5L
                    result.totalPages shouldBe 3
                }
            }
            When("검색어 앞뒤에 공백이 있으면") {
                Then("공백을 뺀 검색어로 목록과 전체 건수를 같은 조건으로 조회한다") {
                    val normalized = SearchScoreRejectionsQuery(null, null, 20, 0, "대회")
                    every { scoreRejectionPersistencePort.findAllBySearchCondition(normalized) } returns emptyList()
                    every { scoreRejectionPersistencePort.countBySearchCondition(normalized) } returns 0L

                    service.execute(SearchScoreRejectionsQuery(null, null, 20, 0, "  대회  ")).totalElements shouldBe 0L
                }
            }
            When("검색어가 공백뿐이면") {
                Then("검색어 없이 조회한다") {
                    val normalized = SearchScoreRejectionsQuery(null, null, 20, 0, null)
                    every { scoreRejectionPersistencePort.findAllBySearchCondition(normalized) } returns emptyList()
                    every { scoreRejectionPersistencePort.countBySearchCondition(normalized) } returns 0L

                    service.execute(SearchScoreRejectionsQuery(null, null, 20, 0, "   ")).totalPages shouldBe 0
                }
            }
            When("검색어가 100자를 넘으면") {
                Then("INVALID_SEARCH_KEYWORD 예외가 발생한다") {
                    shouldThrow<GsmcException> {
                        service.execute(SearchScoreRejectionsQuery(null, null, 20, 0, "가".repeat(101)))
                    }.errorCode shouldBe ErrorCode.INVALID_SEARCH_KEYWORD
                }
            }
            When("페이지 번호가 음수면") {
                Then("INVALID_PAGE 예외가 발생한다") {
                    shouldThrow<GsmcException> { service.execute(SearchScoreRejectionsQuery(null, null, 20, -1)) }
                        .errorCode shouldBe ErrorCode.INVALID_PAGE
                }
            }
            When("페이지 크기가 범위를 벗어나면") {
                Then("INVALID_PAGE_SIZE 예외가 발생한다") {
                    shouldThrow<GsmcException> { service.execute(SearchScoreRejectionsQuery(null, null, 101, 0)) }
                        .errorCode shouldBe ErrorCode.INVALID_PAGE_SIZE
                }
            }
        }

        Given("학생이") {
            When("반려 사례를 조회하면") {
                Then("FORBIDDEN 예외가 발생하고 조회하지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT

                    shouldThrow<GsmcException> { service.execute(SearchScoreRejectionsQuery(null, null, 20, 0)) }
                        .errorCode shouldBe ErrorCode.FORBIDDEN
                    verify(exactly = 0) { scoreRejectionPersistencePort.findAllBySearchCondition(any()) }
                }
            }
        }
    })
