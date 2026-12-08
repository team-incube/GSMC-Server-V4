package team.incube.gsmc.domain.member.port.out

import team.incube.gsmc.domain.member.Homeroom

/**
 * 교사 담임 학급의 조회·저장을 추상화하는 아웃바운드 포트 인터페이스입니다.
 */
interface HomeroomPersistencePort {
    /**
     * 같은 교사의 담임 학급 저장 요청을 직렬화하기 위해 교사 사용자 행에 쓰기 잠금을 건다.
     * 잠금은 호출한 트랜잭션이 끝날 때까지 유지된다.
     *
     * @param userId 교사 사용자 식별자
     */
    fun lockByUserId(userId: Long)

    /**
     * 교사의 담임 학급을 조회한다.
     *
     * @param userId 교사 사용자 식별자
     * @return 담임 학급, 아직 응답하지 않았으면 null
     */
    fun findByUserId(userId: Long): Homeroom?

    /**
     * 학급의 담임으로 등록된 교사의 담임 학급을 조회한다.
     *
     * @param grade 학년
     * @param classNumber 반
     * @return 해당 학급의 담임 학급, 등록된 담임이 없으면 null
     */
    fun findByGradeAndClassNumber(
        grade: Int,
        classNumber: Int,
    ): Homeroom?

    /**
     * 교사의 담임 학급을 저장한다. 이미 있으면 덮어쓴다.
     *
     * @param homeroom 저장할 담임 학급
     * @return 저장된 담임 학급
     * @throws team.incube.gsmc.global.exception.GsmcException 다른 교사가 같은 학급에 먼저 등록되면
     * [team.incube.gsmc.global.exception.ErrorCode.HOMEROOM_ALREADY_ASSIGNED]
     */
    fun save(homeroom: Homeroom): Homeroom
}
