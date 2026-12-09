package team.incube.gsmc.domain.project.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import team.incube.gsmc.domain.project.port.out.DataGsmProjectCachePort

class ModifyDataGsmProjectCacheServiceTest :
    BehaviorSpec({
        val cachePort = mockk<DataGsmProjectCachePort>()
        val service = ModifyDataGsmProjectCacheService(cachePort)

        beforeEach {
            clearAllMocks()
            every { cachePort.invalidateAll() } just runs
            every { cachePort.releaseEventProcessed(any()) } just runs
        }

        Given("처음 보는 이벤트 id일 때") {
            Then("이벤트를 선점한 뒤 캐시를 무효화한다") {
                every { cachePort.tryMarkEventProcessed("evt_1") } returns true

                service.execute("evt_1")

                verifyOrder {
                    cachePort.tryMarkEventProcessed("evt_1")
                    cachePort.invalidateAll()
                }
                verify(exactly = 0) { cachePort.releaseEventProcessed(any()) }
            }
        }

        Given("이미 선점된 이벤트 id일 때") {
            Then("다시 무효화하지 않는다") {
                every { cachePort.tryMarkEventProcessed("evt_1") } returns false

                service.execute("evt_1")

                verify(exactly = 0) { cachePort.invalidateAll() }
            }
        }

        Given("캐시 무효화 자체가 실패할 때") {
            Then("선점을 해제해 재전송 시 다시 무효화를 시도할 수 있다") {
                every { cachePort.tryMarkEventProcessed("evt_1") } returns true
                every { cachePort.invalidateAll() } throws IllegalStateException("Redis 장애")

                shouldThrow<IllegalStateException> { service.execute("evt_1") }

                verify(exactly = 1) { cachePort.releaseEventProcessed("evt_1") }
            }
        }
    })
