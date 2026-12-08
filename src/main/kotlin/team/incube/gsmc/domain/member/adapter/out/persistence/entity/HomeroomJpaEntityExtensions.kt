package team.incube.gsmc.domain.member.adapter.out.persistence.entity

import team.incube.gsmc.domain.member.Homeroom

fun HomeroomJpaEntity.toDomain(): Homeroom =
    Homeroom(
        userId = userId,
        grade = grade,
        classNumber = classNumber,
    )

fun Homeroom.toEntity(): HomeroomJpaEntity =
    HomeroomJpaEntity(
        userId = userId,
        grade = grade,
        classNumber = classNumber,
    )
