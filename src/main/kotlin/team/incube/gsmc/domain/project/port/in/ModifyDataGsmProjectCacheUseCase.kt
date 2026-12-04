@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.project.port.`in`

/** DataGSM 프로젝트 변경 이벤트를 받아 목록 캐시를 무효화한다. */
interface ModifyDataGsmProjectCacheUseCase {
    /** 같은 [eventId]를 이미 처리해 무효화에 성공했으면 다시 무효화하지 않는다. */
    fun execute(eventId: String)
}
