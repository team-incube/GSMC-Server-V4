package team.incube.gsmc.domain.auth.adapter.out.oauth

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties(prefix = "security.oauth")
data class OAuthProperties(
    val clientId: String,
    val clientSecret: String,
    /** 교사용(admin) 프론트 origin 목록. 이 origin의 redirectUri로 로그인하면 교사용 접속으로 본다. */
    val adminOrigins: List<String>,
    /** DataGSM OAuth 토큰 교환·사용자 정보 조회 호출의 연결 타임아웃. SDK 기본값(30초)은 클라이언트 타임아웃보다 길어 직접 설정한다. */
    val connectTimeout: Duration = Duration.ofSeconds(3),
    /** DataGSM OAuth 토큰 교환·사용자 정보 조회 호출의 읽기·쓰기 타임아웃. */
    val readTimeout: Duration = Duration.ofSeconds(5),
)
