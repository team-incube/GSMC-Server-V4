package team.incube.gsmc.domain.file.adapter.out.persistence

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.springframework.data.redis.RedisConnectionFailureException
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.core.ValueOperations
import team.incube.gsmc.domain.file.port.out.FileStoragePort
import java.time.Duration

class FileAccessUrlCachePersistenceAdapterTest :
    BehaviorSpec({
        val redisTemplate = mockk<RedisTemplate<String, String>>()
        val valueOperations = mockk<ValueOperations<String, String>>()
        val adapter = FileAccessUrlCachePersistenceAdapter(redisTemplate)

        beforeEach {
            clearMocks(redisTemplate, valueOperations)
            every { redisTemplate.opsForValue() } returns valueOperations
        }

        Given("캐시 TTL을 확인할 때") {
            When("서명 TTL과 비교하면") {
                Then("서명 TTL보다 짧아 캐시에서 꺼낸 URL이 만료되지 않는다") {
                    FileAccessUrlCachePersistenceAdapter.CACHE_TTL shouldBeLessThan FileStoragePort.DOWNLOAD_URL_TTL
                    FileAccessUrlCachePersistenceAdapter.CACHE_TTL shouldBe Duration.ofMinutes(50)
                }
            }
        }

        Given("캐시에 URL이 저장되어 있을 때") {
            When("find를 호출하면") {
                Then("접두사가 붙은 키로 조회한 URL을 반환한다") {
                    every { valueOperations.get("file:access-url:key-1") } returns "https://s3.example.com/cached"

                    adapter.find("key-1") shouldBe "https://s3.example.com/cached"
                }
            }
        }

        Given("URL을 캐싱할 때") {
            When("save를 호출하면") {
                Then("접두사가 붙은 키에 CACHE_TTL로 저장한다") {
                    every { valueOperations.set(any(), any(), any<Duration>()) } just runs

                    adapter.save("key-1", "https://s3.example.com/download")

                    verify(exactly = 1) {
                        valueOperations.set(
                            "file:access-url:key-1",
                            "https://s3.example.com/download",
                            FileAccessUrlCachePersistenceAdapter.CACHE_TTL,
                        )
                    }
                }
            }
        }

        Given("Redis 조회 중 장애가 발생할 때") {
            When("find를 호출하면") {
                Then("예외를 던지지 않고 캐시 미스(null)로 처리한다") {
                    every { valueOperations.get(any()) } throws RedisConnectionFailureException("redis timeout")

                    val result = shouldNotThrowAny { adapter.find("key-1") }

                    result.shouldBeNull()
                }
            }
        }

        Given("Redis 저장 중 장애가 발생할 때") {
            When("save를 호출하면") {
                Then("예외를 밖으로 던지지 않고 삼킨다") {
                    every { valueOperations.set(any(), any(), any<Duration>()) } throws
                        RedisConnectionFailureException("redis timeout")

                    shouldNotThrowAny { adapter.save("key-1", "https://s3.example.com/download") }
                }
            }
        }

        Given("Redis 접근 예외가 아닌 오류가 발생할 때") {
            When("find를 호출하면") {
                Then("캐시 미스로 삼키지 않고 그대로 전파한다") {
                    every { valueOperations.get(any()) } throws IllegalStateException("unexpected")

                    shouldThrow<IllegalStateException> { adapter.find("key-1") }
                }
            }

            When("save를 호출하면") {
                Then("삼키지 않고 그대로 전파한다") {
                    every { valueOperations.set(any(), any(), any<Duration>()) } throws
                        IllegalStateException("unexpected")

                    shouldThrow<IllegalStateException> { adapter.save("key-1", "https://s3.example.com/download") }
                }
            }
        }

        Given("내려받기용 URL을 캐싱할 때") {
            When("같은 파일을 다른 이름으로 저장하면") {
                Then("파일 이름마다 다른 키에 저장하고 같은 키로 조회한다") {
                    val keys = mutableListOf<String>()
                    every { valueOperations.set(capture(keys), any(), any<Duration>()) } just runs

                    adapter.saveAttachment("key-1", "TOEIC_성적표_2105.pdf", "https://s3.example.com/a")
                    adapter.saveAttachment("key-1", "TOEIC_증빙_2105.pdf", "https://s3.example.com/b")

                    keys.size shouldBe 2
                    keys.all { it.startsWith("file:download-url:key-1:") } shouldBe true
                    (keys[0] != keys[1]) shouldBe true

                    every { valueOperations.get(keys[0]) } returns "https://s3.example.com/a"
                    adapter.findAttachment("key-1", "TOEIC_성적표_2105.pdf") shouldBe "https://s3.example.com/a"
                }
            }
            When("Redis 조회가 실패하면") {
                Then("캐시 미스로 처리한다") {
                    every { valueOperations.get(any()) } throws RedisConnectionFailureException("down")

                    adapter.findAttachment("key-1", "a.pdf").shouldBeNull()
                }
            }
            When("Redis 저장이 실패하면") {
                Then("예외를 전파하지 않는다") {
                    every { valueOperations.set(any(), any(), any<Duration>()) } throws
                        RedisConnectionFailureException("down")

                    shouldNotThrowAny { adapter.saveAttachment("key-1", "a.pdf", "https://s3.example.com/a") }
                }
            }
        }
    })
