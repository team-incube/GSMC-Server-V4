package team.incube.gsmc.domain.member.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import team.incube.gsmc.domain.member.Homeroom
import team.incube.gsmc.domain.member.port.out.HomeroomPersistencePort
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil

class FetchMyHomeroomServiceTest :
    BehaviorSpec({
        val homeroomPersistencePort = mockk<HomeroomPersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service = FetchMyHomeroomService(homeroomPersistencePort, memberUtil)

        beforeEach {
            clearAllMocks()
            every { memberUtil.getCurrentUserId() } returns 1L
        }

        Given("교사가 담임 학급을 조회할 때") {
            When("저장된 담임 학급이 있으면") {
                Then("담임 학급을 반환한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every { homeroomPersistencePort.findByUserId(1L) } returns Homeroom(1L, 2, 3)

                    service.execute() shouldBe Homeroom(1L, 2, 3)
                }
            }
            When("아직 응답하지 않았으면") {
                Then("null을 반환한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                    every { homeroomPersistencePort.findByUserId(1L) } returns null

                    service.execute().shouldBeNull()
                }
            }
        }

        Given("학생이 담임 학급을 조회하면") {
            When("요청하면") {
                Then("FORBIDDEN 예외가 발생한다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT

                    shouldThrow<GsmcException> { service.execute() }.errorCode shouldBe ErrorCode.FORBIDDEN
                }
            }
        }
    })
