package team.incube.gsmc.domain.auth.adapter.out.oauth

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "security.oauth")
data class OAuthProperties(
    val clientId: String,
    val clientSecret: String,
    /** 교사용(admin) 프론트 origin 목록. 이 origin의 redirectUri로 로그인하면 교사용 접속으로 본다. */
    val adminOrigins: List<String>,
)
