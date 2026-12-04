package team.incube.gsmc.domain.project.adapter.out.openapi

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpStatus
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import team.incube.gsmc.domain.project.DataGsmProject
import team.incube.gsmc.domain.project.DataGsmProjectParticipant
import team.incube.gsmc.domain.project.DataGsmProjectStatus
import team.incube.gsmc.domain.project.adapter.out.openapi.dto.DataGsmApiResponseDto
import team.incube.gsmc.domain.project.adapter.out.openapi.dto.DataGsmProjectDto
import team.incube.gsmc.domain.project.adapter.out.openapi.dto.DataGsmProjectPageDto
import team.incube.gsmc.domain.project.adapter.out.openapi.dto.DataGsmProjectParticipantDto
import team.incube.gsmc.domain.project.adapter.out.openapi.dto.toDomain
import team.incube.gsmc.domain.project.port.out.CacheSaveOutcome
import team.incube.gsmc.domain.project.port.out.DataGsmProjectCachePort
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import java.net.URI
import java.time.Clock
import java.time.Instant
import java.util.function.Function

class DataGsmProjectApiAdapterTest :
    BehaviorSpec({
        val restClient = mockk<RestClient>()
        val uriSpec = mockk<RestClient.RequestHeadersUriSpec<*>>()
        val requestSpec = mockk<RestClient.RequestHeadersSpec<*>>()
        val responseSpec = mockk<RestClient.ResponseSpec>()
        val cachePort = mockk<DataGsmProjectCachePort>()
        val participantIndexSingleFlight = mockk<DataGsmProjectParticipantIndexSingleFlight>()
        val properties = DataGsmOpenApiProperties("https://openapi.example.com", "test-key")
        val adapter =
            DataGsmProjectApiAdapter(
                restClient,
                cachePort,
                DataGsmProjectSingleFlight(),
                participantIndexSingleFlight,
                properties,
            )
        val participant =
            DataGsmProjectParticipant(
                10L,
                "학생",
                "student@gsm.hs.kr",
                "1001",
                "소프트웨어",
                "M",
            )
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
        val projectDto =
            DataGsmProjectDto(
                1L,
                "프로젝트",
                "설명",
                2026,
                null,
                "ACTIVE",
                null,
                listOf(DataGsmProjectParticipantDto(10L, "학생", "student@gsm.hs.kr", 1001L, "소프트웨어", "M")),
            )

        beforeEach {
            clearAllMocks()
            every { cachePort.findByParticipantEmail(any()) } returns null
            every { cachePort.isParticipantIndexAvailable() } returns false
            every { cachePort.saveParticipantIndex(any()) } just runs
            every { cachePort.invalidationVersion() } returns null
            every { cachePort.saveAllIfUnchanged(any(), any()) } returns CacheSaveOutcome.SAVED
            every { participantIndexSingleFlight.load(any()) } answers {
                firstArg<() -> List<DataGsmProject>?>().invoke()
            }
        }

        Given("DataGSM 프로젝트에 아이콘 URL이 있을 때") {
            Then("로고 URL로 변환한다") {
                projectDto.copy(iconUrl = "https://cdn.datagsm.kr/project-icons/icon.png").toDomain().logoUrl shouldBe
                    "https://cdn.datagsm.kr/project-icons/icon.png"
            }
        }

        Given("참여자 인덱스가 존재할 때") {
            Then("참여자 조회 경로에서는 전체 프로젝트 캐시를 읽지 않는다") {
                every { cachePort.findByParticipantEmail("student@gsm.hs.kr") } returns listOf(project)

                adapter.findActiveProjectsByParticipantEmail("student@gsm.hs.kr") shouldBe listOf(project)

                verify(exactly = 0) { cachePort.findAll() }
            }

            Then("외부 페이지 요청 없이 참여 프로젝트만 반환한다") {
                every { cachePort.findByParticipantEmail("student@gsm.hs.kr") } returns listOf(project)

                adapter.findActiveProjectsByParticipantEmail("student@gsm.hs.kr") shouldBe listOf(project)

                verify(exactly = 0) { restClient.get() }
                verify(exactly = 0) { cachePort.saveAllIfUnchanged(any(), any()) }
            }

            Then("서로 다른 이메일 요청도 같은 캐시를 재사용한다") {
                every { cachePort.findByParticipantEmail("student@gsm.hs.kr") } returns listOf(project)
                every { cachePort.findByParticipantEmail("other@gsm.hs.kr") } returns emptyList()

                adapter.findActiveProjectsByParticipantEmail("student@gsm.hs.kr") shouldBe listOf(project)
                adapter.findActiveProjectsByParticipantEmail("other@gsm.hs.kr") shouldBe emptyList()

                verify(exactly = 0) { cachePort.findAll() }
                verify(exactly = 0) { restClient.get() }
            }
        }

        Given("기존 전체 프로젝트 캐시만 존재할 때") {
            Then("전체 목록을 한 번 읽어 참여자 인덱스를 구성한다") {
                every { cachePort.findByParticipantEmail("student@gsm.hs.kr") } returnsMany
                    listOf(null, listOf(project))
                every { cachePort.isParticipantIndexAvailable() } returns false
                every { cachePort.findAll() } returns listOf(project)

                adapter.findActiveProjectsByParticipantEmail("student@gsm.hs.kr") shouldBe listOf(project)

                verify(exactly = 1) { cachePort.findAll() }
                verify(exactly = 1) { cachePort.saveParticipantIndex(listOf(project)) }
                verify(exactly = 0) { restClient.get() }
            }

            Then("인덱스 저장이 실패해도 기존 전체 목록의 결과를 반환한다") {
                every { cachePort.findByParticipantEmail("student@gsm.hs.kr") } returns null
                every { cachePort.isParticipantIndexAvailable() } returns false
                every { cachePort.findAll() } returns listOf(project)

                adapter.findActiveProjectsByParticipantEmail("student@gsm.hs.kr") shouldBe listOf(project)

                verify(exactly = 1) { cachePort.findAll() }
                verify(exactly = 1) { cachePort.saveParticipantIndex(listOf(project)) }
                verify(exactly = 0) { restClient.get() }
            }
        }

        Given("전체 프로젝트 캐시가 없을 때") {
            Then("모든 페이지를 조회하고 전체 목록을 전역 캐시에 저장한다") {
                every { cachePort.isParticipantIndexAvailable() } returnsMany listOf(false, true)
                every { cachePort.findAll() } returns null
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returns DataGsmApiResponseDto(data = DataGsmProjectPageDto(1, 1, listOf(projectDto)))

                adapter.findActiveProjectsByParticipantEmail("student@gsm.hs.kr") shouldBe listOf(project)

                verify(exactly = 1) { restClient.get() }
                verify(exactly = 1) { cachePort.saveAllIfUnchanged(listOf(project), null) }
                verify(exactly = 0) { cachePort.saveParticipantIndex(any()) }
            }
        }

        Given("캐시 생성 뒤 DataGSM의 참여자와 설명이 변경될 때") {
            Then("기존 세대에서는 이전 결과를 반환하고 무효화 뒤 새 목록을 가져온다") {
                val newParticipant = participant.copy(participantEmail = "new@gsm.hs.kr")
                val updated = project.copy(description = "새 설명", participants = listOf(newParticipant))
                val updatedDto =
                    projectDto.copy(
                        description = "새 설명",
                        participants =
                            listOf(DataGsmProjectParticipantDto(10L, "학생", "new@gsm.hs.kr", 1001L, "소프트웨어", "M")),
                    )
                var invalidated = false
                every { cachePort.findByParticipantEmail(any()) } answers {
                    if (invalidated) {
                        null
                    } else if (firstArg<String>() ==
                        participant.participantEmail
                    ) {
                        listOf(project)
                    } else {
                        emptyList()
                    }
                }
                every { cachePort.findAll() } returns null
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returns DataGsmApiResponseDto(data = DataGsmProjectPageDto(1, 1, listOf(updatedDto)))

                adapter.findActiveProjectsByParticipantEmail(participant.participantEmail) shouldBe listOf(project)
                adapter.findActiveProjectsByParticipantEmail(newParticipant.participantEmail) shouldBe emptyList()
                invalidated = true
                adapter.findActiveProjectsByParticipantEmail(participant.participantEmail) shouldBe emptyList()
                adapter.findActiveProjectsByParticipantEmail(newParticipant.participantEmail) shouldBe listOf(updated)

                verify(exactly = 2) { restClient.get() }
            }
        }

        Given("기존 캐시가 만료될 때") {
            Then("만료 전에는 이전 설명을 반환하고 만료 뒤에는 새 설명을 반환한다") {
                val updated = project.copy(description = "새 설명")
                every { cachePort.findByParticipantEmail(participant.participantEmail) } returnsMany
                    listOf(listOf(project), null, null)
                every { cachePort.findAll() } returns null
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returns
                    DataGsmApiResponseDto(
                        data = DataGsmProjectPageDto(1, 1, listOf(projectDto.copy(description = "새 설명"))),
                    )

                adapter.findActiveProjectsByParticipantEmail(participant.participantEmail) shouldBe listOf(project)
                adapter.findActiveProjectsByParticipantEmail(participant.participantEmail) shouldBe listOf(updated)

                verify(exactly = 1) { restClient.get() }
            }
        }

        Given("변경 이벤트가 전체 목록 조회 도중 도착할 때") {
            Then("이전 세대를 저장하지 않고 새 목록을 다시 조회한다") {
                val updated = project.copy(description = "새 설명")
                val updatedDto = projectDto.copy(description = "새 설명")
                every { cachePort.findAll() } returns null
                every { cachePort.invalidationVersion() } returnsMany listOf(null, "new-version")
                every { cachePort.saveAllIfUnchanged(any(), any()) } returnsMany
                    listOf(CacheSaveOutcome.VERSION_CHANGED, CacheSaveOutcome.SAVED)
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returnsMany
                    listOf(
                        DataGsmApiResponseDto(data = DataGsmProjectPageDto(1, 1, listOf(projectDto))),
                        DataGsmApiResponseDto(data = DataGsmProjectPageDto(1, 1, listOf(updatedDto))),
                    )

                adapter.findActiveProjectsByParticipantEmail(participant.participantEmail) shouldBe listOf(updated)

                verify(exactly = 1) { cachePort.saveAllIfUnchanged(listOf(project), null) }
                verify(exactly = 1) { cachePort.saveAllIfUnchanged(listOf(updated), "new-version") }
                verify(exactly = 2) { restClient.get() }
            }
        }

        Given("인덱스 세대 키가 TTL 만료나 eviction으로 사라져 캐시 저장만 실패할 때") {
            Then("DataGSM 조회는 이미 성공했으므로 재시도 없이 조회한 목록을 그대로 반환한다") {
                every { cachePort.findAll() } returns null
                every { cachePort.saveAllIfUnchanged(any(), any()) } returns CacheSaveOutcome.SAVE_FAILED
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returns DataGsmApiResponseDto(data = DataGsmProjectPageDto(1, 1, listOf(projectDto)))

                adapter.findActiveProjectsByParticipantEmail(participant.participantEmail) shouldBe listOf(project)

                // 버전 변경이 아니므로 다시 조회하지 않고 1회 호출로 끝낸다.
                verify(exactly = 1) { restClient.get() }
                verify(exactly = 1) { cachePort.saveAllIfUnchanged(any(), any()) }
            }
        }

        Given("무효화 버전이 재시도 한도 내내 계속 바뀔 때") {
            Then("DataGSM 호출은 매번 성공했어도 캐시 경합 오류로 응답하고 낡은 결과를 반환하지 않는다") {
                every { cachePort.findAll() } returns null
                every { cachePort.saveAllIfUnchanged(any(), any()) } returns CacheSaveOutcome.VERSION_CHANGED
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returns DataGsmApiResponseDto(data = DataGsmProjectPageDto(1, 1, listOf(projectDto)))

                val exception =
                    shouldThrow<GsmcException> {
                        adapter.findActiveProjectsByParticipantEmail(participant.participantEmail)
                    }

                exception.errorCode shouldBe ErrorCode.DATAGSM_PROJECT_CACHE_CONTENTION
                verify(exactly = 3) { restClient.get() }
                verify(exactly = 3) { cachePort.saveAllIfUnchanged(any(), any()) }
            }
        }

        Given("전체 프로젝트 캐시가 없어 재조회가 필요할 때") {
            Then("재조회를 SingleFlight로 합쳐 수행한다") {
                val singleFlight = mockk<DataGsmProjectSingleFlight>()
                val adapterWithMock =
                    DataGsmProjectApiAdapter(
                        restClient,
                        cachePort,
                        singleFlight,
                        participantIndexSingleFlight,
                        properties,
                    )
                every { cachePort.findAll() } returns null
                every { singleFlight.load(any()) } returns listOf(project)

                adapterWithMock.findActiveProjectsByParticipantEmail("student@gsm.hs.kr") shouldBe listOf(project)

                verify(exactly = 1) { singleFlight.load(any()) }
                verify(exactly = 0) { restClient.get() }
            }

            Then("대표 요청이 막 채워둔 캐시가 있으면 외부 API를 호출하지 않는다") {
                val singleFlight = mockk<DataGsmProjectSingleFlight>()
                val adapterWithMock =
                    DataGsmProjectApiAdapter(
                        restClient,
                        cachePort,
                        singleFlight,
                        participantIndexSingleFlight,
                        properties,
                    )
                // 합류 블록을 그대로 실행시켜, 블록 안에서 캐시를 한 번 더 확인하는지 검증한다.
                every { singleFlight.load(any()) } answers { firstArg<() -> List<DataGsmProject>>().invoke() }
                every { cachePort.findAll() } returnsMany listOf(null, listOf(project))

                adapterWithMock.findActiveProjectsByParticipantEmail("student@gsm.hs.kr") shouldBe listOf(project)

                verify(exactly = 2) { cachePort.findAll() }
                verify(exactly = 0) { restClient.get() }
                verify(exactly = 0) { cachePort.saveAllIfUnchanged(any(), any()) }
            }
        }

        Given("캐시된 전체 목록에 참여 프로젝트가 없을 때") {
            Then("빈 목록을 반환한다") {
                every { cachePort.findByParticipantEmail("other@gsm.hs.kr") } returns emptyList()

                adapter.findActiveProjectsByParticipantEmail("other@gsm.hs.kr") shouldBe emptyList()
                verify(exactly = 0) { cachePort.findAll() }
            }
        }

        Given("DataGSM 프로젝트가 여러 페이지로 반환될 때") {
            Then("모든 페이지를 하나의 전체 목록으로 합쳐 캐시한다") {
                val secondProjectDto = projectDto.copy(id = 2L, name = "두 번째 프로젝트", participants = emptyList())
                val secondProject = project.copy(dgProjectId = 2L, name = "두 번째 프로젝트", participants = emptyList())
                every { cachePort.findAll() } returns null
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returnsMany
                    listOf(
                        DataGsmApiResponseDto(data = DataGsmProjectPageDto(2, 2, listOf(projectDto))),
                        DataGsmApiResponseDto(data = DataGsmProjectPageDto(2, 2, listOf(secondProjectDto))),
                    )

                adapter.findActiveProjectsByParticipantEmail("student@gsm.hs.kr") shouldBe listOf(project)

                verify(exactly = 2) { restClient.get() }
                verify(exactly = 1) { cachePort.saveAllIfUnchanged(listOf(project, secondProject), null) }
            }
        }

        Given("두 번째 페이지가 404를 반환할 때") {
            Then("일부 목록을 캐시하지 않고 실패를 반환한다") {
                every { cachePort.findAll() } returns null
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returns DataGsmApiResponseDto(data = DataGsmProjectPageDto(2, 2, listOf(projectDto))) andThenThrows
                    org.springframework.web.client.HttpClientErrorException.create(
                        org.springframework.http.HttpStatus.NOT_FOUND,
                        "Not Found",
                        org.springframework.http.HttpHeaders.EMPTY,
                        ByteArray(0),
                        null,
                    )

                shouldThrow<GsmcException> {
                    adapter.findActiveProjectsByParticipantEmail("student@gsm.hs.kr")
                }.errorCode shouldBe ErrorCode.DATAGSM_API_CALL_FAILED
                verify(exactly = 0) { cachePort.saveAllIfUnchanged(any(), any()) }
            }
        }

        Given("외부 API가 최대 페이지 수를 넘는 totalPages를 반환할 때") {
            Then("순회를 중단하고 일부 목록을 캐시하지 않는다") {
                every { cachePort.findAll() } returns null
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returns DataGsmApiResponseDto(data = DataGsmProjectPageDto(51, 5_100, listOf(projectDto)))

                val exception =
                    shouldThrow<GsmcException> {
                        adapter.findActiveProjectsByParticipantEmail("student@gsm.hs.kr")
                    }

                exception.errorCode shouldBe ErrorCode.DATAGSM_API_CALL_FAILED
                verify(exactly = 1) { restClient.get() }
                verify(exactly = 0) { cachePort.saveAllIfUnchanged(any(), any()) }
            }
        }

        Given("전체 목록 순회가 전체 시간 상한을 넘을 때") {
            Then("다음 페이지를 요청하지 않고 일부 목록을 캐시하지 않는다") {
                val clock = mockk<Clock>()
                val start = Instant.parse("2026-10-10T00:00:00Z")
                every { clock.instant() } returnsMany
                    listOf(
                        start,
                        start,
                        start.plus(properties.totalTimeout).plusMillis(1),
                    )
                val adapterWithClock =
                    DataGsmProjectApiAdapter(
                        restClient,
                        cachePort,
                        DataGsmProjectSingleFlight(),
                        participantIndexSingleFlight,
                        properties,
                        clock,
                    )
                every { cachePort.findAll() } returns null
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returns DataGsmApiResponseDto(data = DataGsmProjectPageDto(3, 3, listOf(projectDto)))

                val exception =
                    shouldThrow<GsmcException> {
                        adapterWithClock.findActiveProjectsByParticipantEmail("student@gsm.hs.kr")
                    }

                exception.errorCode shouldBe ErrorCode.DATAGSM_API_CALL_FAILED
                verify(exactly = 1) { restClient.get() }
                verify(exactly = 0) { cachePort.saveAllIfUnchanged(any(), any()) }
            }
        }

        Given("DataGSM 호출이 일시적으로 실패할 때") {
            beforeEach {
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
            }

            Then("5xx 응답 뒤 재시도에 성공하면 결과를 반환한다") {
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } throws HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE) andThen
                    DataGsmApiResponseDto(data = DataGsmProjectPageDto(1, 1, listOf(projectDto)))

                adapter.findProjectById(1L) shouldBe project
                verify(exactly = 2) { restClient.get() }
            }

            Then("연결 실패가 반복되면 최대 2회까지만 요청하고 연동 실패로 응답한다") {
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } throws ResourceAccessException("connection refused")

                val exception = shouldThrow<GsmcException> { adapter.findProjectById(1L) }

                exception.errorCode shouldBe ErrorCode.DATAGSM_API_CALL_FAILED
                verify(exactly = 2) { restClient.get() }
            }

            Then("재시도 대기 중 인터럽트되면 재요청 없이 연동 실패로 응답하고 인터럽트 상태를 유지한다") {
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } throws ResourceAccessException("connection refused")

                Thread.currentThread().interrupt()
                val exception = shouldThrow<GsmcException> { adapter.findProjectById(1L) }
                val interrupted = Thread.interrupted()

                exception.errorCode shouldBe ErrorCode.DATAGSM_API_CALL_FAILED
                interrupted shouldBe true
                verify(exactly = 1) { restClient.get() }
            }

            Then("4xx 응답은 재시도하지 않는다") {
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } throws HttpClientErrorException(HttpStatus.BAD_REQUEST)

                val exception = shouldThrow<GsmcException> { adapter.findProjectById(1L) }

                exception.errorCode shouldBe ErrorCode.DATAGSM_API_CALL_FAILED
                verify(exactly = 1) { restClient.get() }
            }
        }

        Given("프로젝트 ID를 조회할 때") {
            Then("기존 단건 조회 동작을 사용한다") {
                every { restClient.get() } returns uriSpec
                every { uriSpec.uri(any<Function<org.springframework.web.util.UriBuilder, URI>>()) } returns requestSpec
                every { requestSpec.retrieve() } returns responseSpec
                every {
                    responseSpec.body(any<ParameterizedTypeReference<DataGsmApiResponseDto<DataGsmProjectPageDto>>>())
                } returns DataGsmApiResponseDto(data = DataGsmProjectPageDto(1, 1, listOf(projectDto)))

                adapter.findProjectById(1L) shouldBe project
                verify(exactly = 0) { cachePort.findAll() }
            }
        }
    })
