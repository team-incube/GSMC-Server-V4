package team.incube.gsmc.domain.member.adapter.out.persistence

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.dao.DataIntegrityViolationException
import team.incube.gsmc.domain.member.Homeroom
import team.incube.gsmc.domain.member.adapter.out.persistence.entity.HomeroomJpaEntity
import team.incube.gsmc.domain.member.adapter.out.persistence.repository.HomeroomJpaRepository
import team.incube.gsmc.domain.user.adapter.out.persistence.entity.UserJpaEntity
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import java.sql.SQLIntegrityConstraintViolationException

class HomeroomPersistenceAdapterTest :
    BehaviorSpec({
        val repository = mockk<HomeroomJpaRepository>()
        val entityManager = mockk<EntityManager>()
        val adapter = HomeroomPersistenceAdapter(repository, entityManager)

        beforeEach { clearAllMocks() }

        Given("교사 단위 잠금을 걸 때") {
            When("교사 ID를 전달하면") {
                Then("user_tb 행을 PESSIMISTIC_WRITE로 조회한다") {
                    every {
                        entityManager.find(UserJpaEntity::class.java, 1L, LockModeType.PESSIMISTIC_WRITE)
                    } returns mockk()

                    adapter.lockByUserId(1L)

                    verify(exactly = 1) {
                        entityManager.find(UserJpaEntity::class.java, 1L, LockModeType.PESSIMISTIC_WRITE)
                    }
                }
            }
        }

        Given("담임 학급을 저장할 때") {
            When("제약 위반이 없으면") {
                Then("저장된 엔티티를 도메인으로 변환해 반환한다") {
                    every { repository.saveAndFlush(any()) } returns HomeroomJpaEntity(1L, 1, 2)

                    adapter.save(Homeroom(1L, 1, 2)) shouldBe Homeroom(1L, 1, 2)
                }
            }
            When("학급 유니크 제약을 위반하면") {
                Then("HOMEROOM_ALREADY_ASSIGNED 예외로 변환해 던진다") {
                    every { repository.saveAndFlush(any()) } throws
                        DataIntegrityViolationException(
                            "duplicate homeroom",
                            SQLIntegrityConstraintViolationException(
                                "Duplicate entry '1-2' for key 'homeroom_tb.uk_homeroom_grade_class_number'",
                            ),
                        )

                    shouldThrow<GsmcException> { adapter.save(Homeroom(1L, 1, 2)) }
                        .errorCode shouldBe ErrorCode.HOMEROOM_ALREADY_ASSIGNED
                }
            }
            When("다른 제약 위반이 발생하면") {
                Then("변환하지 않고 그대로 던진다") {
                    val original =
                        DataIntegrityViolationException(
                            "fk violation",
                            SQLIntegrityConstraintViolationException("a foreign key constraint fails"),
                        )
                    every { repository.saveAndFlush(any()) } throws original

                    shouldThrow<DataIntegrityViolationException> {
                        adapter.save(
                            Homeroom(1L, 1, 2),
                        )
                    } shouldBeSameInstanceAs
                        original
                }
            }
        }
    })
