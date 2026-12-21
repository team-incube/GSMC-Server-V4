package team.incube.gsmc.global.config

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean
import org.springframework.core.io.ClassPathResource
import org.springframework.util.AntPathMatcher

/**
 * 인증 API에 OAuth code/state, Access·Refresh 토큰이 평문으로 로깅되지 않는지 검증한다.
 * the-sdk의 LoggingFilter는 [sdk.logging.not-logging-urls]에 매칭되는 경로의 Request/Response Body를 로깅하지 않으므로,
 * 실제 application.yaml에 설정된 패턴으로 인증 API 경로를 매칭해 확인한다.
 */
class AuthLoggingExclusionTest :
    BehaviorSpec({
        Given("application.yaml의 sdk.logging.not-logging-urls 설정이 있으면") {
            Then("인증 API 경로가 로깅 제외 대상에 포함된다") {
                val yamlProperties =
                    YamlPropertiesFactoryBean()
                        .apply { setResources(ClassPathResource("application.yaml")) }
                        .`object`!!

                val notLoggingUrls =
                    yamlProperties
                        .stringPropertyNames()
                        .filter { it.startsWith("sdk.logging.not-logging-urls[") }
                        .sortedBy { it.substringAfter("[").substringBefore("]").toInt() }
                        .map { yamlProperties.getProperty(it) }

                val matcher = AntPathMatcher()
                val authPaths =
                    listOf(
                        "/api/auth/signin",
                        "/api/auth/token/refresh",
                        "/api/auth/signout",
                        "/api/auth/authorization-url",
                    )

                authPaths.forEach { path ->
                    val isExcluded = notLoggingUrls.any { pattern -> matcher.match(pattern, path) }
                    isExcluded shouldBe true
                }
            }
        }
    })
