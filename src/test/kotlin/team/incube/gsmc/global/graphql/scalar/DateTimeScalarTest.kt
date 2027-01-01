package team.incube.gsmc.global.graphql.scalar

import graphql.GraphQLContext
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale

class DateTimeScalarTest :
    BehaviorSpec({
        val coercing = DateTimeScalar.DateTime.coercing
        val context = GraphQLContext.getDefault()
        val locale = Locale.KOREA

        fun serialize(value: Any): String = coercing.serialize(value, context, locale) as String

        Given("UTC 기준으로 저장된 LocalDateTime이 있을 때") {
            val utc = LocalDateTime.of(2026, 12, 31, 6, 0, 0)

            When("직렬화하면") {
                val result = serialize(utc)

                Then("같은 순간의 한국 시간으로 내려준다") {
                    result shouldBe "2026-12-31T15:00:00+09:00"
                }

                Then("파싱한 순간이 원래 UTC 시각과 같다") {
                    OffsetDateTime.parse(result).toInstant() shouldBe utc.toInstant(ZoneOffset.UTC)
                }
            }
        }

        Given("UTC 기준 LocalDateTime이 한국 날짜로는 다음 날일 때") {
            val utc = LocalDateTime.of(2026, 12, 31, 20, 30, 15)

            When("직렬화하면") {
                Then("날짜도 한국 기준으로 바뀐다") {
                    serialize(utc) shouldBe "2027-01-01T05:30:15+09:00"
                }
            }
        }

        Given("LocalDateTime이 아닌 시간 타입이 있을 때") {
            Then("OffsetDateTime은 오프셋을 유지한다") {
                serialize(OffsetDateTime.of(2026, 12, 31, 15, 0, 0, 0, ZoneOffset.ofHours(9))) shouldBe
                    "2026-12-31T15:00:00+09:00"
            }

            Then("Instant는 UTC로 내려준다") {
                serialize(Instant.parse("2026-12-31T06:00:00Z")) shouldBe "2026-12-31T06:00:00Z"
            }
        }
    })
