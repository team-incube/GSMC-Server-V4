package team.incube.gsmc.domain.auth.adapter.out.oauth

import okhttp3.OkHttpClient
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import team.themoment.datagsm.sdk.oauth.DataGsmOAuthClient
import team.themoment.datagsm.sdk.oauth.http.OkHttpClientImpl

@Configuration
class DataGsmOAuthConfig(
    private val oAuthProperties: OAuthProperties,
) {
    /**
     * SDK 기본 HTTP 클라이언트는 connect/read/write 타임아웃이 모두 30초로 고정되어 있어,
     * 클라이언트(axios) 타임아웃보다 길어질 수 있다. [OAuthProperties]의 값으로 직접 구성한다.
     */
    @Bean
    fun dataGsmOAuthClient(): DataGsmOAuthClient =
        DataGsmOAuthClient
            .builder(oAuthProperties.clientId, oAuthProperties.clientSecret)
            .httpClient(OkHttpClientImpl(buildOkHttpClient(oAuthProperties)))
            .build()

    companion object {
        fun buildOkHttpClient(oAuthProperties: OAuthProperties): OkHttpClient =
            OkHttpClient
                .Builder()
                .connectTimeout(oAuthProperties.connectTimeout)
                .readTimeout(oAuthProperties.readTimeout)
                .writeTimeout(oAuthProperties.readTimeout)
                .build()
    }
}
