package team.incube.gsmc.domain.member.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import team.incube.gsmc.domain.member.Homeroom
import team.incube.gsmc.domain.member.port.out.HomeroomPersistencePort
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil

class ModifyMyHomeroomServiceTest :
    BehaviorSpec({
        val homeroomPersistencePort = mockk<HomeroomPersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service = ModifyMyHomeroomService(homeroomPersistencePort, memberUtil)

        beforeEach {
            clearAllMocks()
            every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
            every { memberUtil.getCurrentUserId() } returns 1L
            every { homeroomPersistencePort.lockByUserId(1L) } just runs
            every { homeroomPersistencePort.save(any()) } answers { firstArg() }
        }

        Given("교사가 아닌 사용자가") {
            When("담임 학급을 저장하면") {
                Then("FORBIDDEN 예외가 발생하고 저장하지 않는다") {
                    every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT

                    shouldThrow<GsmcException> { service.execute(1, 2) }
                        .errorCode shouldBe ErrorCode.FORBIDDEN
                    verify(exactly = 0) { homeroomPersistencePort.save(any()) }
                }
            }
        }

        Given("교사가 학년과 반을 입력할 때") {
            When("담임이 없는 학급이면") {
                Then("교사 단위 잠금을 건 뒤 중복을 확인하고 담임 학급을 저장한다") {
                    every { homeroomPersistencePort.findByGradeAndClassNumber(1, 2) } returns null

                    service.execute(1, 2) shouldBe Homeroom(1L, 1, 2)
                    verifyOrder {
                        homeroomPersistencePort.lockByUserId(1L)
                        homeroomPersistencePort.findByGradeAndClassNumber(1, 2)
                        homeroomPersistencePort.save(Homeroom(1L, 1, 2))
                    }
                }
            }
            When("본인이 이미 담임인 학급이면") {
                Then("그대로 저장한다") {
                    every { homeroomPersistencePort.findByGradeAndClassNumber(1, 2) } returns Homeroom(1L, 1, 2)

                    service.execute(1, 2) shouldBe Homeroom(1L, 1, 2)
                }
            }
            When("다른 교사가 이미 담임인 학급이면") {
                Then("HOMEROOM_ALREADY_ASSIGNED 예외가 발생한다") {
                    every { homeroomPersistencePort.findByGradeAndClassNumber(1, 2) } returns Homeroom(2L, 1, 2)

                    shouldThrow<GsmcException> { service.execute(1, 2) }
                        .errorCode shouldBe ErrorCode.HOMEROOM_ALREADY_ASSIGNED
                    verify(exactly = 0) { homeroomPersistencePort.save(any()) }
                }
            }
            When("학년이 범위를 벗어나면") {
                Then("INVALID_GRADE 예외가 발생한다") {
                    shouldThrow<GsmcException> { service.execute(4, 1) }
                        .errorCode shouldBe ErrorCode.INVALID_GRADE
                }
            }
            When("반이 범위를 벗어나면") {
                Then("INVALID_CLASS_NUMBER 예외가 발생한다") {
                    shouldThrow<GsmcException> { service.execute(1, 5) }
                        .errorCode shouldBe ErrorCode.INVALID_CLASS_NUMBER
                }
            }
        }

        Given("교사가 학년과 반 중 하나만 입력하면") {
            When("저장을 요청하면") {
                Then("INVALID_HOMEROOM 예외가 발생하고 잠금을 걸지 않는다") {
                    shouldThrow<GsmcException> { service.execute(1, null) }
                        .errorCode shouldBe ErrorCode.INVALID_HOMEROOM
                    shouldThrow<GsmcException> { service.execute(null, 2) }
                        .errorCode shouldBe ErrorCode.INVALID_HOMEROOM
                    verify(exactly = 0) { homeroomPersistencePort.lockByUserId(any()) }
                }
            }
        }

        Given("교사가 학년과 반을 모두 비우면") {
            When("저장을 요청하면") {
                Then("교사 단위 잠금을 건 뒤 담임이 아닌 것으로 저장하고 학급 중복은 확인하지 않는다") {
                    service.execute(null, null) shouldBe Homeroom(1L, null, null)
                    verify(exactly = 1) { homeroomPersistencePort.lockByUserId(1L) }
                    verify(exactly = 0) { homeroomPersistencePort.findByGradeAndClassNumber(any(), any()) }
                }
            }
        }
    })
