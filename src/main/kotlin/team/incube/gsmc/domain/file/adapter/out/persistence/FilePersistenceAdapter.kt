package team.incube.gsmc.domain.file.adapter.out.persistence

import jakarta.persistence.EntityManager
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.evidence.adapter.out.persistence.entity.EvidenceJpaEntity
import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.file.FileDisplayName
import team.incube.gsmc.domain.file.adapter.out.persistence.entity.FileJpaEntity
import team.incube.gsmc.domain.file.adapter.out.persistence.entity.toDomain
import team.incube.gsmc.domain.file.adapter.out.persistence.entity.toEntity
import team.incube.gsmc.domain.file.adapter.out.persistence.repository.FileJpaRepository
import team.incube.gsmc.domain.file.port.out.FilePersistencePort
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreJpaEntity
import team.incube.gsmc.domain.user.adapter.out.persistence.entity.UserJpaEntity
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.adapter.Adapter
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException

/**
 * 업로드 파일 영속성 처리를 담당하는 아웃바운드 어댑터 클래스입니다.
 * [FilePersistencePort]를 구현합니다. score/evidence 연결은 기존 연결 상태를 조건으로 포함한 벌크 UPDATE로
 * 처리해 다른 대상의 연결을 덮어쓰지 않습니다. 연결 해제처럼 엔티티 상태를 바꾸는 작업은 불변 필드 특성상
 * 기존 값을 유지한 새 엔티티를 같은 ID로 저장(update)합니다.
 */
@Adapter(direction = PortDirection.OUTBOUND)
class FilePersistenceAdapter(
    private val fileJpaRepository: FileJpaRepository,
    private val entityManager: EntityManager,
) : FilePersistencePort {
    override fun findById(fileId: Long): File? = fileJpaRepository.findById(fileId).orElse(null)?.toDomain()

    override fun findByIdForUpdate(fileId: Long): File? = fileJpaRepository.findByIdForUpdate(fileId)?.toDomain()

    override fun findAllByIdIn(fileIds: Collection<Long>): List<File> =
        if (fileIds.isEmpty()) emptyList() else fileJpaRepository.findAllByFileIdIn(fileIds).map { it.toDomain() }

    override fun findByFileKey(fileKey: String): File? = fileJpaRepository.findByFileKey(fileKey)?.toDomain()

    override fun findAllByEvidenceId(evidenceId: Long): List<File> =
        fileJpaRepository.findAllByEvidenceEvidenceId(evidenceId).map { it.toDomain() }

    override fun findAllByEvidenceIdIn(evidenceIds: Collection<Long>): List<File> =
        if (evidenceIds.isEmpty()) {
            emptyList()
        } else {
            fileJpaRepository.findAllByEvidenceEvidenceIdIn(evidenceIds).map {
                it.toDomain()
            }
        }

    override fun findAllByUserId(userId: Long): List<File> =
        fileJpaRepository.findAllByUserUserId(userId).map { it.toDomain() }

    override fun save(file: File): File {
        val user = entityManager.getReference(UserJpaEntity::class.java, file.userId)
        return fileJpaRepository.save(file.toEntity(user)).toDomain()
    }

    override fun deleteById(fileId: Long) {
        fileJpaRepository.deleteById(fileId)
    }

    override fun linkToEvidence(
        fileId: Long,
        evidenceId: Long,
    ) {
        if (fileJpaRepository.linkToEvidenceIfAvailable(fileId, evidenceId) == 0) {
            throwLinkFailure(fileId)
        }
    }

    override fun unlinkFromEvidence(fileId: Long) {
        val entity = fileJpaRepository.findById(fileId).orElse(null) ?: return
        fileJpaRepository.save(entity.copy(evidence = null))
    }

    override fun unlinkAllFromEvidence(evidenceId: Long) {
        fileJpaRepository.unlinkAllFromEvidence(evidenceId)
    }

    override fun linkToScore(
        fileId: Long,
        scoreId: Long,
    ) {
        if (fileJpaRepository.linkToScoreIfAvailable(fileId, scoreId) == 0) {
            throwLinkFailure(fileId)
        }
    }

    override fun unlinkFromScore(fileId: Long) {
        fileJpaRepository.unlinkFromScore(fileId)
    }

    override fun isLinkedToApprovedScore(fileId: Long): Boolean =
        fileJpaRepository.existsByFileIdAndScoreScoreStatus(fileId, ScoreStatus.APPROVED)

    override fun isLinkedToProject(fileId: Long): Boolean =
        entityManager
            .createQuery(
                "select 1 from ProjectJpaEntity p join p.files f where f.fileId = :fileId",
            ).setParameter("fileId", fileId)
            .setMaxResults(1)
            .resultList
            .isNotEmpty()

    override fun isLinkedToProjectDraft(fileId: Long): Boolean =
        entityManager
            .createQuery(
                "select 1 from ProjectDraftJpaEntity d join d.files f where f.fileId = :fileId",
            ).setParameter("fileId", fileId)
            .setMaxResults(1)
            .resultList
            .isNotEmpty()

    /**
     * 점수의 카테고리·학생 학적과 연결된 파일을 조회해 [FileDisplayName]으로 이름을 만들고 파일별로 갱신한다.
     * JLPT·JPT는 TOEIC과 카테고리 행을 공유하므로 신청 당시 시험 종류를 카테고리 이름으로 쓴다.
     */
    override fun refreshDisplayNamesByScoreId(scoreId: Long) {
        val source =
            entityManager
                .createQuery(
                    "select c.categoryKoreanName, s.submittedCategoryType, u.userGrade, u.userClassNumber, " +
                        "u.userNumber, e.evidenceId " +
                        "from ScoreJpaEntity s join s.category c join s.user u left join s.evidence e " +
                        "where s.scoreId = :scoreId",
                    Array<Any?>::class.java,
                ).setParameter("scoreId", scoreId)
                .resultList
                .firstOrNull() ?: return
        val categoryLabel = (source[1] as CategoryType?)?.name ?: source[0] as String
        val evidenceId = source[5] as Long?

        val files =
            fileJpaRepository.findAllByScoreScoreId(scoreId) +
                (evidenceId?.let { fileJpaRepository.findAllByEvidenceEvidenceId(it) } ?: emptyList())
        files.forEach { file ->
            val displayName =
                FileDisplayName.of(
                    categoryLabel = categoryLabel,
                    documentType = file.documentType,
                    grade = source[2] as Int?,
                    classNumber = source[3] as Int?,
                    number = source[4] as Int?,
                    originalName = file.fileOriginalName,
                )
            if (displayName != file.fileDisplayName) fileJpaRepository.updateDisplayName(file.fileId, displayName)
        }
    }

    override fun refreshDisplayNamesByEvidenceId(evidenceId: Long) {
        entityManager
            .createQuery(
                "select s.scoreId from ScoreJpaEntity s where s.evidence.evidenceId = :evidenceId",
                Long::class.javaObjectType,
            ).setParameter("evidenceId", evidenceId)
            .resultList
            .forEach { refreshDisplayNamesByScoreId(it) }
    }

    private fun throwLinkFailure(fileId: Long): Nothing {
        val errorCode =
            if (fileJpaRepository.existsById(fileId)) {
                ErrorCode.FILE_ALREADY_LINKED
            } else {
                ErrorCode.FILE_NOT_FOUND
            }
        throw GsmcException(errorCode)
    }

    private fun FileJpaEntity.copy(
        score: ScoreJpaEntity? = this.score,
        evidence: EvidenceJpaEntity? = this.evidence,
    ): FileJpaEntity =
        FileJpaEntity(
            fileId = fileId,
            user = user,
            score = score,
            evidence = evidence,
            fileKey = fileKey,
            fileOriginalName = fileOriginalName,
            fileStoredName = fileStoredName,
            documentType = documentType,
            fileDisplayName = fileDisplayName,
        )
}
