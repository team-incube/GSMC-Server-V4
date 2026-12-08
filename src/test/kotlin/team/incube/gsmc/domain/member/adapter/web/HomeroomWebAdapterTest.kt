package team.incube.gsmc.domain.member.adapter.web

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import team.incube.gsmc.domain.member.Homeroom
import team.incube.gsmc.domain.member.port.`in`.FetchMyHomeroomUseCase
import team.incube.gsmc.domain.member.port.`in`.ModifyMyHomeroomUseCase

class HomeroomWebAdapterTest :
    BehaviorSpec({
        val fetchMyHomeroomUseCase = mockk<FetchMyHomeroomUseCase>()
        val modifyMyHomeroomUseCase = mockk<ModifyMyHomeroomUseCase>()
        val webAdapter = HomeroomWebAdapter(fetchMyHomeroomUseCase, modifyMyHomeroomUseCase)

        beforeEach { clearAllMocks() }

        Given("myHomeroom 쿼리를 호출할 때") {
            When("아직 응답하지 않은 교사면") {
                Then("answered가 false인 응답을 반환한다") {
                    every { fetchMyHomeroomUseCase.execute() } returns null

                    webAdapter.myHomeroom() shouldBe HomeroomPayload(false, null, null)
                }
            }
            When("담임이 아니라고 응답한 교사면") {
                Then("answered가 true이고 학년·반이 null인 응답을 반환한다") {
                    every { fetchMyHomeroomUseCase.execute() } returns Homeroom(1L, null, null)

                    webAdapter.myHomeroom() shouldBe HomeroomPayload(true, null, null)
                }
            }
        }

        Given("updateMyHomeroom 뮤테이션을 호출할 때") {
            When("학년과 반을 전달하면") {
                Then("UseCase에 위임한 결과를 반환한다") {
                    every { modifyMyHomeroomUseCase.execute(2, 3) } returns Homeroom(1L, 2, 3)

                    webAdapter.updateMyHomeroom(UpdateMyHomeroomInput(2, 3)) shouldBe HomeroomPayload(true, 2, 3)
                }
            }
        }
    })
