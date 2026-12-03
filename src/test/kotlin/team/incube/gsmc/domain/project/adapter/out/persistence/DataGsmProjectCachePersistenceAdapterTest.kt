package team.incube.gsmc.domain.project.adapter.out.persistence

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.springframework.data.redis.core.HashOperations
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.core.ValueOperations
import org.springframework.data.redis.core.script.RedisScript
import team.incube.gsmc.domain.project.DataGsmProject
import team.incube.gsmc.domain.project.DataGsmProjectParticipant
import team.incube.gsmc.domain.project.DataGsmProjectStatus
import team.incube.gsmc.domain.project.port.out.CacheSaveOutcome
import tools.jackson.databind.ObjectMapper
import java.util.concurrent.TimeUnit

class DataGsmProjectCachePersistenceAdapterTest :
    BehaviorSpec({
        val redisTemplate = mockk<RedisTemplate<String, String>>()
        val valueOperations = mockk<ValueOperations<String, String>>()
        val hashOperations = mockk<HashOperations<String, String, String>>()
        val objectMapper = mockk<ObjectMapper>()
        val adapter = DataGsmProjectCachePersistenceAdapter(redisTemplate, objectMapper)
        val participant =
            DataGsmProjectParticipant(1L, "학생", "student@example.com", "1001", "소프트웨어", "M")
        val project =
            DataGsmProject(
                1L,
                "프로젝트",
                "설명",
                2026,
                null,
                DataGsmProjectStatus.ACTIVE,
                null,
                listOf(participant),
            )
        val projects = listOf(project)

        beforeEach {
            clearAllMocks()
            every { redisTemplate.opsForValue() } returns valueOperations
            every { redisTemplate.opsForHash<String, String>() } returns hashOperations
        }

        Given("활성 참여자 인덱스가 존재할 때") {
            Then("해당 참여자의 작은 목록만 역직렬화하고 전체 캐시는 읽지 않는다") {
                val field = DataGsmProjectParticipantIndex.participantField("student@example.com")
                every { valueOperations.get("dg-project:v2:participant-index:active") } returns "generation"
                every {
                    hashOperations.multiGet(
                        "dg-project:v2:participant-index:generation",
                        listOf("__ready__", field),
                    )
                } returns listOf("1", "participant-json")
                every {
                    objectMapper.readValue(
                        "participant-json",
                        any<tools.jackson.core.type.TypeReference<List<DataGsmProject>>>(),
                    )
                } returns projects

                adapter.findByParticipantEmail("student@example.com") shouldBe projects

                verify(exactly = 0) { valueOperations.get("dg-project:v2:active-all") }
            }

            Then("참여 프로젝트가 없는 이메일도 캐시 적중인 빈 목록으로 처리한다") {
                val field = DataGsmProjectParticipantIndex.participantField("none@example.com")
                every { valueOperations.get("dg-project:v2:participant-index:active") } returns "generation"
                every {
                    hashOperations.multiGet(
                        "dg-project:v2:participant-index:generation",
                        listOf("__ready__", field),
                    )
                } returns listOf("1", null)

                adapter.findByParticipantEmail("none@example.com") shouldBe emptyList()

                verify(exactly = 0) {
                    objectMapper.readValue(any<String>(), any<tools.jackson.core.type.TypeReference<Any>>())
                }
            }
        }

        Given("참여자 인덱스가 없거나 손상됐을 때") {
            Then("인덱스 미스로 처리한다") {
                every { valueOperations.get("dg-project:v2:participant-index:active") } returns null

                adapter.findByParticipantEmail("student@example.com") shouldBe null
                adapter.isParticipantIndexAvailable() shouldBe false
            }

            Then("잘못된 JSON의 활성 포인터를 조건부로 무효화한다") {
                val field = DataGsmProjectParticipantIndex.participantField("student@example.com")
                every { valueOperations.get("dg-project:v2:participant-index:active") } returns "generation"
                every {
                    hashOperations.multiGet(
                        "dg-project:v2:participant-index:generation",
                        listOf("__ready__", field),
                    )
                } returns listOf("1", "broken")
                every {
                    objectMapper.readValue(
                        "broken",
                        any<tools.jackson.core.type.TypeReference<List<DataGsmProject>>>(),
                    )
                } throws IllegalArgumentException("잘못된 JSON")
                every {
                    redisTemplate.execute(
                        any<RedisScript<Long>>(),
                        listOf("dg-project:v2:participant-index:active"),
                        "generation",
                    )
                } returns 1L

                adapter.findByParticipantEmail("student@example.com") shouldBe null

                verify(exactly = 1) {
                    redisTemplate.execute(
                        any<RedisScript<Long>>(),
                        listOf("dg-project:v2:participant-index:active"),
                        "generation",
                    )
                }
            }
        }

        Given("전체 프로젝트 캐시가 존재할 때") {
            Then("저장된 전체 목록을 반환한다") {
                every { valueOperations.get("dg-project:v2:active-all") } returns "json"
                every {
                    objectMapper.readValue("json", any<tools.jackson.core.type.TypeReference<List<DataGsmProject>>>())
                } returns projects

                adapter.findAll() shouldBe projects
            }
        }

        Given("무효화 버전을 조회할 때") {
            Then("저장된 버전을 그대로 반환한다") {
                every { valueOperations.get("dg-project:v2:invalidation-version") } returns "version-1"

                adapter.invalidationVersion() shouldBe "version-1"
            }

            Then("버전이 없으면 null을 반환한다") {
                every { valueOperations.get("dg-project:v2:invalidation-version") } returns null

                adapter.invalidationVersion() shouldBe null
            }

            Then("Redis 조회가 실패하면 예외를 전파하지 않고 null을 반환한다") {
                every { valueOperations.get("dg-project:v2:invalidation-version") } throws RuntimeException("Redis 장애")

                adapter.invalidationVersion() shouldBe null
            }
        }

        Given("전체 목록을 새로 저장할 때") {
            Then("새 세대를 완성한 뒤 전체 캐시와 활성 포인터를 원자적으로 전환한다") {
                every { objectMapper.writeValueAsString(projects) } returnsMany listOf("full-json", "participant-json")
                every { hashOperations.putAll(any(), any()) } just runs
                every { redisTemplate.execute(any<RedisScript<Long>>(), any(), *anyVararg()) } returns 1L

                adapter.saveAllIfUnchanged(projects, null) shouldBe CacheSaveOutcome.SAVED

                verify(exactly = 1) { hashOperations.putAll(any(), any()) }
                verify(exactly = 1) {
                    redisTemplate.execute(
                        any<RedisScript<Long>>(),
                        match { keys ->
                            keys.size == 4 &&
                                keys[0] == "dg-project:v2:invalidation-version" &&
                                keys[1] == "dg-project:v2:active-all" &&
                                keys[3] == "dg-project:v2:participant-index:active"
                        },
                        "",
                        "full-json",
                        TimeUnit.HOURS.toMillis(24).toString(),
                        any(),
                        (TimeUnit.HOURS.toMillis(24) - 1_000).toString(),
                    )
                }
            }

            Then("빈 전체 목록도 완성 표시가 있는 세대로 활성화한다") {
                every { objectMapper.writeValueAsString(emptyList<DataGsmProject>()) } returns "[]"
                every { redisTemplate.execute(any<RedisScript<Long>>(), any(), *anyVararg()) } returns 1L

                adapter.saveAllIfUnchanged(emptyList(), null) shouldBe CacheSaveOutcome.SAVED

                verify(exactly = 2) { redisTemplate.execute(any<RedisScript<Long>>(), any(), *anyVararg()) }
                verify(exactly = 0) { hashOperations.putAll(any(), any()) }
            }

            Then("인덱스 세대 키가 eviction 등으로 사라지면 버전 변경과 구분해 저장 실패로 처리한다") {
                every { objectMapper.writeValueAsString(projects) } returnsMany listOf("full-json", "participant-json")
                every { hashOperations.putAll(any(), any()) } just runs
                every { redisTemplate.execute(any<RedisScript<Long>>(), any(), *anyVararg()) } returns -1L

                adapter.saveAllIfUnchanged(projects, null) shouldBe CacheSaveOutcome.SAVE_FAILED
            }
        }

        Given("프로젝트 변경 이벤트를 받을 때") {
            Then("캐시 버전을 바꾸고 전체 목록과 활성 인덱스를 함께 지운다") {
                every { redisTemplate.execute(any<RedisScript<Long>>(), any(), *anyVararg()) } returns 1L

                adapter.invalidateAll()

                verify(exactly = 1) {
                    redisTemplate.execute(
                        any<RedisScript<Long>>(),
                        listOf(
                            "dg-project:v2:invalidation-version",
                            "dg-project:v2:active-all",
                            "dg-project:v2:participant-index:active",
                        ),
                        any(),
                    )
                }
            }
        }

        Given("전체 목록 갱신과 변경 이벤트가 겹칠 때") {
            Then("변경 전 버전의 새 세대를 활성화하지 않는다") {
                every { objectMapper.writeValueAsString(projects) } returnsMany listOf("full-json", "participant-json")
                every { hashOperations.putAll(any(), any()) } just runs
                every { redisTemplate.execute(any<RedisScript<Long>>(), any(), *anyVararg()) } returnsMany
                    listOf(1L, 0L)

                adapter.saveAllIfUnchanged(projects, "previous-version") shouldBe CacheSaveOutcome.VERSION_CHANGED

                verify(exactly = 1) {
                    redisTemplate.execute(
                        any<RedisScript<Long>>(),
                        match { keys ->
                            keys.size == 4 &&
                                keys[0] == "dg-project:v2:invalidation-version" &&
                                keys[1] == "dg-project:v2:active-all" &&
                                keys[3] == "dg-project:v2:participant-index:active"
                        },
                        "previous-version",
                        "full-json",
                        TimeUnit.HOURS.toMillis(24).toString(),
                        any(),
                        (TimeUnit.HOURS.toMillis(24) - 1_000).toString(),
                    )
                }
            }
        }

        Given("기존 전체 캐시만 존재할 때") {
            Then("전체 캐시의 남은 TTL로 참여자 인덱스를 활성화한다") {
                every { redisTemplate.getExpire("dg-project:v2:active-all", TimeUnit.MILLISECONDS) } returnsMany
                    listOf(60_000L, 55_000L)
                every { objectMapper.writeValueAsString(projects) } returnsMany
                    listOf("full-json", "participant-json")
                every { hashOperations.putAll(any(), any()) } just runs
                every { redisTemplate.execute(any<RedisScript<Long>>(), any(), *anyVararg()) } returns 1L

                adapter.saveParticipantIndex(projects)

                verify(exactly = 1) {
                    redisTemplate.execute(
                        any<RedisScript<Long>>(),
                        match { keys ->
                            keys.size == 3 &&
                                keys[0] == "dg-project:v2:active-all" &&
                                keys[2] == "dg-project:v2:participant-index:active"
                        },
                        "54000",
                        any(),
                        "full-json",
                    )
                }
            }

            Then("세대 구성 실패 시 활성 포인터를 바꾸지 않는다") {
                every { redisTemplate.getExpire("dg-project:v2:active-all", TimeUnit.MILLISECONDS) } returns 60_000L
                every { objectMapper.writeValueAsString(projects) } returnsMany
                    listOf("full-json", "participant-json")
                every { redisTemplate.execute(any<RedisScript<Long>>(), any(), *anyVararg()) } returns 1L
                every { hashOperations.putAll(any(), any()) } throws RuntimeException("Redis 장애")

                adapter.saveParticipantIndex(projects)

                verify(exactly = 0) {
                    redisTemplate.execute(
                        any<RedisScript<Long>>(),
                        match { keys -> keys.size == 3 },
                        *anyVararg(),
                    )
                }
            }

            Then("전체 캐시 만료 직전에는 오래 남는 참여자 인덱스를 만들지 않는다") {
                every { redisTemplate.getExpire("dg-project:v2:active-all", TimeUnit.MILLISECONDS) } returns 500L

                adapter.saveParticipantIndex(projects)

                verify(exactly = 0) { redisTemplate.execute(any<RedisScript<Long>>(), any(), *anyVararg()) }
            }
        }

        Given("Redis 조회 또는 저장에 실패할 때") {
            Then("예외를 외부로 전파하지 않고 캐시 미스 또는 저장 실패로 처리한다") {
                every { valueOperations.get("dg-project:v2:active-all") } throws RuntimeException("Redis 장애")
                adapter.findAll() shouldBe null

                every { objectMapper.writeValueAsString(projects) } throws RuntimeException("직렬화 실패")
                adapter.saveAllIfUnchanged(projects, null) shouldBe CacheSaveOutcome.SAVE_FAILED
            }
        }

        Given("DataGSM 이벤트 id 중복 여부를 확인할 때") {
            Then("처음 보는 이벤트 id는 처리되지 않은 것으로 본다") {
                every { redisTemplate.hasKey("dg-project:v2:event:evt_1") } returns false

                adapter.isEventAlreadyProcessed("evt_1") shouldBe false
            }

            Then("이미 기록된 이벤트 id는 처리된 것으로 본다") {
                every { redisTemplate.hasKey("dg-project:v2:event:evt_1") } returns true

                adapter.isEventAlreadyProcessed("evt_1") shouldBe true
            }

            Then("Redis 조회가 실패하면 처리되지 않은 것으로 간주해 무효화를 막지 않는다") {
                every { redisTemplate.hasKey("dg-project:v2:event:evt_1") } throws RuntimeException("Redis 장애")

                adapter.isEventAlreadyProcessed("evt_1") shouldBe false
            }

            Then("이벤트 id를 처리 완료로 기록한다") {
                every {
                    valueOperations.set(
                        "dg-project:v2:event:evt_1",
                        "1",
                        TimeUnit.HOURS.toMillis(24),
                        TimeUnit.MILLISECONDS,
                    )
                } just runs

                adapter.markEventProcessed("evt_1")

                verify(exactly = 1) {
                    valueOperations.set(
                        "dg-project:v2:event:evt_1",
                        "1",
                        TimeUnit.HOURS.toMillis(24),
                        TimeUnit.MILLISECONDS,
                    )
                }
            }

            Then("기록이 실패해도 예외를 외부로 전파하지 않는다") {
                every {
                    valueOperations.set(
                        "dg-project:v2:event:evt_1",
                        "1",
                        TimeUnit.HOURS.toMillis(24),
                        TimeUnit.MILLISECONDS,
                    )
                } throws RuntimeException("Redis 장애")

                adapter.markEventProcessed("evt_1")
            }
        }
    })
