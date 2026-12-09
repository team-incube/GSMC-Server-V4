package team.incube.gsmc.domain.score.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import team.incube.gsmc.domain.score.MemberPendingScore
import team.incube.gsmc.domain.score.port.out.MemberPersistencePort
import team.incube.gsmc.domain.score.port.out.ScorePersistencePort
import team.incube.gsmc.domain.user.User
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.time.LocalDateTime

class FetchMemberPendingScoresServiceTest :
    BehaviorSpec({
        val scores = mockk<ScorePersistencePort>()
        val members = mockk<MemberPersistencePort>()
        val memberUtil = mockk<MemberUtil>()
        val service = FetchMemberPendingScoresService(scores, members, memberUtil)

        Given("교사가 학급 목록의 학생 ID를 조회하면") {
            Then("대기 없는 학생도 포함하고 요청 순서를 유지하며 각 저장소를 한 번만 조회한다") {
                val latest = LocalDateTime.of(2026, 12, 8, 10, 0)
                every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                every { members.findAllByUserIdIn(listOf(2L, 1L, 99L)) } returns
                    listOf(mockk<User> { every { userId } returns 1L }, mockk<User> { every { userId } returns 2L })
                every { scores.findPendingSummariesByUserIdIn(any()) } returns listOf(MemberPendingScore(1L, 2, latest))

                service.execute(listOf(2L, 1L, 99L, 2L)) shouldBe
                    listOf(MemberPendingScore(2L, 0, null), MemberPendingScore(1L, 2, latest))
                verify(exactly = 1) { members.findAllByUserIdIn(any()) }
                verify(exactly = 1) { scores.findPendingSummariesByUserIdIn(any()) }
            }
        }

        Given("학생이 조회하면") {
            Then("저장소 접근 전에 거부한다") {
                every { memberUtil.getCurrentUserRole() } returns UserRole.STUDENT
                shouldThrow<GsmcException> { service.execute(listOf(1L)) }.errorCode shouldBe ErrorCode.FORBIDDEN
            }
        }

        Given("ID 개수가 범위를 벗어나면") {
            Then("요청을 거부한다") {
                every { memberUtil.getCurrentUserRole() } returns UserRole.TEACHER
                shouldThrow<GsmcException> { service.execute(emptyList()) }.errorCode shouldBe
                    ErrorCode.INVALID_MEMBER_IDS_SIZE
                shouldThrow<GsmcException> { service.execute((1L..251L).toList()) }.errorCode shouldBe
                    ErrorCode.INVALID_MEMBER_IDS_SIZE
            }
        }
    })
