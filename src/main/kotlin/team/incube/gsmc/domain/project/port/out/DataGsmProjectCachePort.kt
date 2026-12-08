package team.incube.gsmc.domain.project.port.out

import team.incube.gsmc.domain.project.DataGsmProject

/** [DataGsmProjectCachePort.saveAllIfUnchanged]가 전달하는 저장 시도 결과이다. */
enum class CacheSaveOutcome {
    /** 캐시에 저장했다. */
    SAVED,

    /** 조회를 시작한 뒤 무효화 버전이 실제로 바뀌어 저장하지 않았다. 최신 버전으로 다시 조회해야 한다. */
    VERSION_CHANGED,

    /** 버전은 그대로이지만 인덱스 세대 키가 TTL 만료나 eviction으로 사라져 저장하지 못했다.
     * 조회한 목록 자체는 최신이므로 캐시 없이 그대로 반환해도 된다. */
    SAVE_FAILED,
}

/** DataGSM 전체 ACTIVE 프로젝트 목록 캐시를 추상화하는 포트이다. */
interface DataGsmProjectCachePort {
    /** 참여자 인덱스에서 이메일에 해당하는 ACTIVE 프로젝트를 조회한다. 인덱스가 없거나 손상되면 null을 반환한다. */
    fun findByParticipantEmail(email: String): List<DataGsmProject>?

    /** 완성된 참여자 인덱스가 활성화되어 있는지 확인한다. */
    fun isParticipantIndexAvailable(): Boolean

    /** 캐시된 전체 ACTIVE 프로젝트 목록을 조회한다. 캐시가 없으면 null을 반환한다. */
    fun findAll(): List<DataGsmProject>?

    /** 변경 이벤트가 갱신한 캐시 버전이다. */
    fun invalidationVersion(): String?

    /** 조회를 시작한 뒤 변경 이벤트가 없었을 때만 저장한다. */
    fun saveAllIfUnchanged(
        projects: List<DataGsmProject>,
        expectedVersion: String?,
    ): CacheSaveOutcome

    /** DataGSM 프로젝트 변경 이벤트를 받으면 전체 목록과 활성 참여자 인덱스를 무효화한다. */
    fun invalidateAll()

    /** 기존 전체 목록 캐시의 남은 TTL 안에서 참여자 인덱스를 구성한다. */
    fun saveParticipantIndex(projects: List<DataGsmProject>)

    /** 이벤트 id를 원자적으로 선점한다. 처음 보는 id면 true, 이미 선점된 id면 false를 반환한다. 확인할 수 없으면 true를 반환한다. */
    fun tryMarkEventProcessed(eventId: String): Boolean

    /** 처리에 실패한 이벤트 id의 선점을 해제해 재전송 시 다시 처리할 수 있게 한다. */
    fun releaseEventProcessed(eventId: String)
}
