package team.incube.gsmc.domain.auth.adapter.out.oauth

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.longs.shouldBeLessThan
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import team.themoment.datagsm.sdk.oauth.exception.DataGsmException
import team.themoment.datagsm.sdk.oauth.http.OkHttpClientImpl
import java.time.Duration
import java.util.concurrent.TimeUnit

class DataGsmOAuthConfigTest :
    BehaviorSpec({
        Given("OAuthProperties에 설정된 타임아웃으로 OkHttpClient를 구성할 때") {
            When("서버가 읽기 타임아웃보다 오래 응답을 지연하면") {
                Then("SDK 기본값(30초)이 아니라 설정된 타임아웃 내에 실패한다") {
                    val mockWebServer = MockWebServer()
                    mockWebServer.enqueue(
                        MockResponse()
                            .setHeadersDelay(2, TimeUnit.SECONDS)
                            .setBody("{}"),
                    )
                    mockWebServer.start()

                    val properties =
                        OAuthProperties(
                            clientId = "id",
                            clientSecret = "secret",
                            adminOrigins = emptyList(),
                            connectTimeout = Duration.ofMillis(300),
                            readTimeout = Duration.ofMillis(300),
                        )
                    val httpClient = OkHttpClientImpl(DataGsmOAuthConfig.buildOkHttpClient(properties))

                    try {
                        val start = System.currentTimeMillis()
                        shouldThrow<DataGsmException> {
                            httpClient.get(mockWebServer.url("/").toString(), emptyMap(), emptyMap())
                        }
                        val elapsed = System.currentTimeMillis() - start
                        // 설정된 타임아웃(300ms) 근방에서 실패해야 하며, SDK 기본값인 30초(30000ms)보다 한참 짧아야 한다.
                        elapsed shouldBeLessThan 2000L
                    } finally {
                        httpClient.close()
                        mockWebServer.shutdown()
                    }
                }
            }
        }
    })
