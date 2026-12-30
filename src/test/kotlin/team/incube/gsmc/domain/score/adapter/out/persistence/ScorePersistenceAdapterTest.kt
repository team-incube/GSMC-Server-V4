package team.incube.gsmc.domain.score.adapter.out.persistence

import com.querydsl.core.Tuple
import com.querydsl.core.types.EntityPath
import com.querydsl.core.types.Expression
import com.querydsl.core.types.OrderSpecifier
import com.querydsl.core.types.Predicate
import com.querydsl.jpa.impl.JPADeleteClause
import com.querydsl.jpa.impl.JPAQuery
import com.querydsl.jpa.impl.JPAQueryFactory
import com.querydsl.jpa.impl.JPAUpdateClause
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import jakarta.persistence.EntityManager
import org.springframework.dao.DataIntegrityViolationException
import team.incube.gsmc.domain.category.Category
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.category.EvidenceType
import team.incube.gsmc.domain.category.ScoreCalculationType
import team.incube.gsmc.domain.category.adapter.out.persistence.entity.CategoryJpaEntity
import team.incube.gsmc.domain.category.adapter.out.persistence.entity.QCategoryJpaEntity.categoryJpaEntity
import team.incube.gsmc.domain.evidence.adapter.out.persistence.entity.EvidenceJpaEntity
import team.incube.gsmc.domain.file.adapter.out.persistence.entity.FileJpaEntity
import team.incube.gsmc.domain.file.adapter.out.persistence.entity.QFileJpaEntity.fileJpaEntity
import team.incube.gsmc.domain.file.adapter.out.persistence.repository.FileJpaRepository
import team.incube.gsmc.domain.score.Score
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.SearchPendingScoresQuery
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.QScoreJpaEntity.scoreJpaEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.QScoreUniqueSlotJpaEntity.scoreUniqueSlotJpaEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreJpaEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreSlotKind
import team.incube.gsmc.domain.score.adapter.out.persistence.repository.ScoreJpaRepository
import team.incube.gsmc.domain.score.adapter.out.persistence.repository.ScoreUniqueSlotJpaRepository
import team.incube.gsmc.domain.user.UserRole
import team.incube.gsmc.domain.user.adapter.out.persistence.entity.UserJpaEntity
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import java.time.LocalDateTime

class ScorePersistenceAdapterTest :
    BehaviorSpec({
        val queryFactory = mockk<JPAQueryFactory>()
        val scoreJpaRepository = mockk<ScoreJpaRepository>()
        val scoreUniqueSlotJpaRepository = mockk<ScoreUniqueSlotJpaRepository>()
        val fileJpaRepository = mockk<FileJpaRepository>()
        val entityManager = mockk<EntityManager>()
        val adapter =
            ScorePersistenceAdapter(
                queryFactory,
                scoreJpaRepository,
                scoreUniqueSlotJpaRepository,
                fileJpaRepository,
                entityManager,
            )

        beforeEach { clearAllMocks() }

        val userId = 1L
        val categoryId = 2L

        fun userEntity() =
            UserJpaEntity(
                userId = userId,
                userName = "학생",
                userEmail = "student@gsm.hs.kr",
                userGrade = 2,
                userClassNumber = 3,
                userNumber = 4,
                userRole = UserRole.STUDENT,
            )

        fun categoryEntity(isAccumulated: Boolean) =
            CategoryJpaEntity(
                categoryId = categoryId,
                weight = 1,
                categoryEnglishName = "TOEIC",
                categoryKoreanName = "토익",
                categoryMaximumValue = 10,
                isAccumulated = isAccumulated,
                evidenceType = EvidenceType.FILE,
                categoryType = CategoryType.TOEIC,
                calculationType = ScoreCalculationType.SCORE_BASED,
                conversionDivisor = 100,
            )

        fun category(isAccumulated: Boolean) =
            Category(
                categoryId = categoryId,
                weight = 1,
                categoryEnglishName = "TOEIC",
                categoryKoreanName = "토익",
                categoryMaximumValue = 10,
                isAccumulated = isAccumulated,
                evidenceType = EvidenceType.FILE,
                categoryType = CategoryType.TOEIC,
                calculationType = ScoreCalculationType.SCORE_BASED,
                conversionDivisor = 100,
            )

        fun evidenceEntity(evidenceId: Long) =
            EvidenceJpaEntity(
                evidenceId = evidenceId,
                user = userEntity(),
                evidenceTitle = "근거 자료 $evidenceId",
                evidenceContent = "내용",
            )

        fun scoreEntity(
            scoreId: Long,
            status: ScoreStatus,
            isAccumulated: Boolean = false,
            evidence: EvidenceJpaEntity? = null,
        ) = ScoreJpaEntity(
            scoreId = scoreId,
            user = userEntity(),
            category = categoryEntity(isAccumulated),
            evidence = evidence,
            scoreStatus = status,
            activityName = null,
            scoreValue = 900,
            rejectionReason = null,
            dgProjectId = null,
        )

        fun score(
            scoreId: Long,
            status: ScoreStatus,
            isAccumulated: Boolean = false,
        ) = Score(
            scoreId = scoreId,
            userId = userId,
            category = category(isAccumulated),
            evidence = null,
            files = emptyList(),
            scoreStatus = status,
            activityName = null,
            scoreValue = 900,
            rejectionReason = null,
            dgProjectId = null,
            createdAt = LocalDateTime.now(),
            updatedAt = LocalDateTime.now(),
        )

        fun mockFindByUserIdAndCategoryType(result: ScoreJpaEntity?) {
            val query = mockk<JPAQuery<ScoreJpaEntity>>()
            every { queryFactory.selectFrom(scoreJpaEntity) } returns query
            every { query.join(scoreJpaEntity.user) } returns query
            every { query.join(scoreJpaEntity.category) } returns query
            every { query.leftJoin(scoreJpaEntity.evidence) } returns query
            every { query.fetchJoin() } returns query
            every { query.where(*anyVararg<Predicate>()) } returns query
            every { query.fetchFirst() } returns result

            val fileQuery = mockk<JPAQuery<FileJpaEntity>>()
            every { queryFactory.selectFrom(fileJpaEntity) } returns fileQuery
            every { fileQuery.where(any<Predicate>()) } returns fileQuery
            every { fileQuery.orderBy(any<OrderSpecifier<*>>()) } returns fileQuery
            every { fileQuery.fetch() } returns emptyList()
        }

        fun fileEntity(
            fileId: Long,
            score: ScoreJpaEntity,
        ) = FileJpaEntity(
            fileId = fileId,
            user = userEntity(),
            score = score,
            evidence = null,
            fileKey = "key-$fileId",
            fileOriginalName = "orig-$fileId.png",
            fileStoredName = "stored-$fileId.png",
        )

        fun evidenceFileEntity(
            fileId: Long,
            evidence: EvidenceJpaEntity,
        ) = FileJpaEntity(
            fileId = fileId,
            user = userEntity(),
            score = null,
            evidence = evidence,
            fileKey = "key-$fileId",
            fileOriginalName = "orig-$fileId.png",
            fileStoredName = "stored-$fileId.png",
        )

        /** `fetchOne()`/`fetchFirst()` 둘 다로 끝나는 단건 조회 체인(예: [ScorePersistenceAdapter.findById])을 위한 목입니다. */
        fun mockSingleScoreQuery(result: ScoreJpaEntity?) {
            val query = mockk<JPAQuery<ScoreJpaEntity>>()
            every { queryFactory.selectFrom(scoreJpaEntity) } returns query
            every { query.join(scoreJpaEntity.user) } returns query
            every { query.join(scoreJpaEntity.category) } returns query
            every { query.leftJoin(scoreJpaEntity.evidence) } returns query
            every { query.fetchJoin() } returns query
            // where(Predicate)가 predicate 1개로 호출되면 MockK의 anyVararg 매처가 이를 잡지 못해 별도로 등록한다.
            every { query.where(any<Predicate>()) } returns query
            every { query.where(*anyVararg<Predicate>()) } returns query
            every { query.orderBy(*anyVararg<OrderSpecifier<*>>()) } returns query
            every { query.fetchOne() } returns result
            every { query.fetchFirst() } returns result
        }

        fun mockSingleFileQuery(result: FileJpaEntity?) {
            val fileQuery = mockk<JPAQuery<FileJpaEntity>>()
            every { queryFactory.selectFrom(fileJpaEntity) } returns fileQuery
            every { fileQuery.where(any<Predicate>()) } returns fileQuery
            every { fileQuery.orderBy(any<OrderSpecifier<*>>()) } returns fileQuery
            every { fileQuery.fetch() } returns listOfNotNull(result)
        }

        fun mockMultiScoreQuery(result: List<ScoreJpaEntity>) {
            val query = mockk<JPAQuery<ScoreJpaEntity>>()
            every { queryFactory.selectFrom(scoreJpaEntity) } returns query
            every { query.join(scoreJpaEntity.user) } returns query
            every { query.join(scoreJpaEntity.category) } returns query
            every { query.leftJoin(scoreJpaEntity.evidence) } returns query
            every { query.fetchJoin() } returns query
            every { query.where(any<Predicate>()) } returns query
            every { query.where(*anyVararg<Predicate>()) } returns query
            every { query.fetch() } returns result
        }

        fun mockFileBatchQuery(result: List<FileJpaEntity>) {
            val fileQuery = mockk<JPAQuery<FileJpaEntity>>()
            every { queryFactory.selectFrom(fileJpaEntity) } returns fileQuery
            every { fileQuery.join(fileJpaEntity.score) } returns fileQuery
            every { fileQuery.fetchJoin() } returns fileQuery
            every { fileQuery.where(any<Predicate>()) } returns fileQuery
            every { fileQuery.orderBy(any<OrderSpecifier<*>>()) } returns fileQuery
            every { fileQuery.fetch() } returns result
        }

        Given("findUnapprovedByUserIdAndCategoryType로 조회할 때") {
            When("승인되지 않은 점수가 존재하면") {
                Then("도메인 객체로 변환해 반환한다") {
                    mockFindByUserIdAndCategoryType(scoreEntity(10L, ScoreStatus.PENDING))

                    val result = adapter.findUnapprovedByUserIdAndCategoryType(userId, CategoryType.TOEIC)

                    result?.scoreId shouldBe 10L
                    result?.scoreStatus shouldBe ScoreStatus.PENDING
                }
            }

            When("승인되지 않은 점수가 없으면") {
                Then("null을 반환한다") {
                    mockFindByUserIdAndCategoryType(null)

                    adapter.findUnapprovedByUserIdAndCategoryType(userId, CategoryType.TOEIC).shouldBeNull()
                }
            }
        }

        Given("findApprovedByUserIdAndCategoryType로 조회할 때") {
            When("승인된 점수가 존재하면") {
                Then("도메인 객체로 변환해 반환한다") {
                    mockFindByUserIdAndCategoryType(scoreEntity(11L, ScoreStatus.APPROVED))

                    val result = adapter.findApprovedByUserIdAndCategoryType(userId, CategoryType.TOEIC)

                    result?.scoreId shouldBe 11L
                    result?.scoreStatus shouldBe ScoreStatus.APPROVED
                }
            }

            When("승인된 점수가 없으면") {
                Then("null을 반환한다") {
                    mockFindByUserIdAndCategoryType(null)

                    adapter.findApprovedByUserIdAndCategoryType(userId, CategoryType.TOEIC).shouldBeNull()
                }
            }
        }

        Given("save로 저장할 때") {
            fun mockBaseSave(
                scoreToSave: Score,
                savedEntity: ScoreJpaEntity,
            ) {
                every {
                    entityManager.getReference(UserJpaEntity::class.java, scoreToSave.userId)
                } returns userEntity()
                every {
                    entityManager.getReference(CategoryJpaEntity::class.java, scoreToSave.category.categoryId)
                } returns categoryEntity(scoreToSave.category.isAccumulated)
                every { scoreJpaRepository.save(any()) } returns savedEntity
            }

            When("비누적 카테고리의 신규 점수를 저장하면") {
                Then("새 슬롯을 saveAndFlush로 점유한다") {
                    val newScore = score(0L, ScoreStatus.PENDING, isAccumulated = false)
                    val saved = scoreEntity(100L, ScoreStatus.PENDING, isAccumulated = false)
                    mockBaseSave(newScore, saved)
                    val savedSlot =
                        slot<team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreUniqueSlotJpaEntity>()
                    every { scoreUniqueSlotJpaRepository.saveAndFlush(capture(savedSlot)) } answers
                        { savedSlot.captured }

                    val result = adapter.save(newScore)

                    result.scoreId shouldBe 100L
                    savedSlot.captured.scoreId shouldBe 100L
                    savedSlot.captured.userId shouldBe userId
                    savedSlot.captured.categoryId shouldBe categoryId
                    savedSlot.captured.slotKind shouldBe ScoreSlotKind.UNAPPROVED
                    verify(exactly = 1) { scoreUniqueSlotJpaRepository.saveAndFlush(any()) }
                    verify(exactly = 0) { queryFactory.update(scoreUniqueSlotJpaEntity) }
                }
            }

            When("비누적 카테고리의 기존 점수 상태가 바뀌어 저장되면") {
                Then("QueryDSL 벌크 UPDATE로 슬롯 종류를 갱신한다") {
                    val existingScore = score(5L, ScoreStatus.APPROVED, isAccumulated = false)
                    val saved = scoreEntity(5L, ScoreStatus.APPROVED, isAccumulated = false)
                    mockBaseSave(existingScore, saved)
                    val updateClause = mockk<JPAUpdateClause>()
                    every { queryFactory.update(scoreUniqueSlotJpaEntity) } returns updateClause
                    every {
                        updateClause.set(scoreUniqueSlotJpaEntity.slotKind, ScoreSlotKind.APPROVED)
                    } returns updateClause
                    every { updateClause.where(*anyVararg<Predicate>()) } returns updateClause
                    every { updateClause.execute() } returns 1L

                    val result = adapter.save(existingScore)

                    result.scoreId shouldBe 5L
                    verify(exactly = 1) { updateClause.execute() }
                    verify(exactly = 0) { scoreUniqueSlotJpaRepository.saveAndFlush(any()) }
                }
            }

            When("누적 카테고리 점수를 저장하면") {
                Then("슬롯 동기화를 전혀 수행하지 않는다") {
                    val accumulatedScore = score(0L, ScoreStatus.PENDING, isAccumulated = true)
                    val saved = scoreEntity(200L, ScoreStatus.PENDING, isAccumulated = true)
                    mockBaseSave(accumulatedScore, saved)

                    val result = adapter.save(accumulatedScore)

                    result.scoreId shouldBe 200L
                    verify(exactly = 0) { scoreUniqueSlotJpaRepository.saveAndFlush(any()) }
                    verify(exactly = 0) { queryFactory.update(scoreUniqueSlotJpaEntity) }
                }
            }

            When("동시 요청으로 슬롯 UNIQUE 제약을 위반하면") {
                Then("SCORE_ALREADY_EXISTS 예외로 변환한다") {
                    val newScore = score(0L, ScoreStatus.PENDING, isAccumulated = false)
                    val saved = scoreEntity(101L, ScoreStatus.PENDING, isAccumulated = false)
                    mockBaseSave(newScore, saved)
                    every { scoreUniqueSlotJpaRepository.saveAndFlush(any()) } throws
                        DataIntegrityViolationException("duplicate")

                    val exception = shouldThrow<GsmcException> { adapter.save(newScore) }

                    exception.errorCode shouldBe ErrorCode.SCORE_ALREADY_EXISTS
                }
            }
        }

        Given("deleteById로 삭제할 때") {
            When("점수 ID를 전달하면") {
                Then("슬롯을 먼저 비운 뒤 점수 행을 삭제한다") {
                    val deleteClause = mockk<JPADeleteClause>()
                    every { queryFactory.delete(scoreUniqueSlotJpaEntity) } returns deleteClause
                    every { deleteClause.where(scoreUniqueSlotJpaEntity.scoreId.eq(10L)) } returns deleteClause
                    every { deleteClause.execute() } returns 1L
                    every { scoreJpaRepository.deleteById(10L) } returns Unit

                    adapter.deleteById(10L)

                    verify(exactly = 1) { deleteClause.execute() }
                    verify(exactly = 1) { scoreJpaRepository.deleteById(10L) }
                }
            }
        }

        Given("findById로 조회할 때") {
            When("일치하는 점수가 존재하면") {
                Then("첨부 파일을 병합해 도메인 객체로 반환한다") {
                    val entity = scoreEntity(10L, ScoreStatus.PENDING)
                    mockSingleScoreQuery(entity)
                    mockSingleFileQuery(fileEntity(1L, entity))

                    val result = adapter.findById(10L)

                    result?.scoreId shouldBe 10L
                    result?.file?.fileId shouldBe 1L
                }
            }

            When("일치하는 점수가 없으면") {
                Then("null을 반환한다") {
                    mockSingleScoreQuery(null)

                    adapter.findById(999L).shouldBeNull()
                }
            }

            When("점수에 첨부가 있는 근거 자료가 연결되어 있으면") {
                Then("근거 자료의 첨부 파일을 함께 채워 반환한다") {
                    val evidence = evidenceEntity(5L)
                    mockSingleScoreQuery(scoreEntity(10L, ScoreStatus.PENDING, evidence = evidence))
                    mockSingleFileQuery(null)
                    every { fileJpaRepository.findAllByEvidenceEvidenceId(5L) } returns
                        listOf(evidenceFileEntity(7L, evidence), evidenceFileEntity(8L, evidence))

                    val result = adapter.findById(10L)

                    result?.evidence?.files?.map { it.fileId } shouldBe listOf(7L, 8L)
                }
            }

            When("점수에 근거 자료가 연결되어 있지 않으면") {
                Then("근거 자료 첨부 파일을 조회하지 않는다") {
                    mockSingleScoreQuery(scoreEntity(10L, ScoreStatus.PENDING))
                    mockSingleFileQuery(null)

                    adapter.findById(10L)?.evidence.shouldBeNull()

                    verify(exactly = 0) { fileJpaRepository.findAllByEvidenceEvidenceId(any()) }
                }
            }
        }

        Given("findByIdForUpdate로 조회할 때") {
            When("일치하는 점수가 존재하면") {
                Then("리포지토리의 락 쿼리로 조회해 첨부 파일을 병합한 도메인 객체를 반환한다") {
                    val entity = scoreEntity(10L, ScoreStatus.PENDING)
                    every { scoreJpaRepository.findByIdForUpdate(10L) } returns entity
                    every { entityManager.refresh(entity) } just runs
                    mockSingleFileQuery(fileEntity(1L, entity))

                    val result = adapter.findByIdForUpdate(10L)

                    result?.scoreId shouldBe 10L
                    result?.file?.fileId shouldBe 1L
                    verify(exactly = 1) { scoreJpaRepository.findByIdForUpdate(10L) }
                    verify(exactly = 1) { entityManager.refresh(entity) }
                    verify(exactly = 0) { queryFactory.selectFrom(scoreJpaEntity) }
                }
            }

            When("일치하는 점수가 없으면") {
                Then("null을 반환하고 파일을 조회하지 않는다") {
                    every { scoreJpaRepository.findByIdForUpdate(999L) } returns null

                    adapter.findByIdForUpdate(999L).shouldBeNull()

                    verify(exactly = 0) { queryFactory.selectFrom(fileJpaEntity) }
                }
            }
        }

        Given("isEvidenceLinkedToApprovedScore로 확인할 때") {
            When("증빙에 승인된 점수가 연결되어 있으면") {
                Then("락 조회한 점수 중 승인 상태가 있어 true를 반환한다") {
                    every { scoreJpaRepository.findAllByEvidenceIdForUpdate(5L) } returns
                        listOf(scoreEntity(10L, ScoreStatus.PENDING), scoreEntity(11L, ScoreStatus.APPROVED))

                    adapter.isEvidenceLinkedToApprovedScore(5L) shouldBe true
                }
            }

            When("연결된 점수가 대기·반려뿐이거나 없으면") {
                Then("false를 반환한다") {
                    every { scoreJpaRepository.findAllByEvidenceIdForUpdate(5L) } returns
                        listOf(scoreEntity(10L, ScoreStatus.PENDING), scoreEntity(11L, ScoreStatus.REJECTED))
                    every { scoreJpaRepository.findAllByEvidenceIdForUpdate(6L) } returns emptyList()

                    adapter.isEvidenceLinkedToApprovedScore(5L) shouldBe false
                    adapter.isEvidenceLinkedToApprovedScore(6L) shouldBe false
                }
            }
        }

        Given("findAllByUserId로 조회할 때") {
            When("사용자 ID 하나를 전달하면") {
                Then("findAllByUserIdIn에 위임되어 해당 사용자의 점수 목록을 반환한다") {
                    val entity = scoreEntity(20L, ScoreStatus.APPROVED)
                    mockMultiScoreQuery(listOf(entity))
                    mockFileBatchQuery(emptyList())

                    val result = adapter.findAllByUserId(userId)

                    result.map { it.scoreId } shouldBe listOf(20L)
                }
            }
        }

        Given("findAllByUserIdIn으로 조회할 때") {
            When("userIds가 비어있으면") {
                Then("조회 없이 빈 리스트를 반환한다") {
                    val result = adapter.findAllByUserIdIn(emptyList())

                    result shouldBe emptyList()
                }
            }

            When("조회된 점수가 없으면") {
                Then("파일 조회 없이 빈 리스트를 반환한다") {
                    mockMultiScoreQuery(emptyList())

                    val result = adapter.findAllByUserIdIn(listOf(userId))

                    result shouldBe emptyList()
                }
            }

            When("여러 사용자의 점수가 조회되면") {
                Then("각 점수에 첨부 파일을 병합해 반환한다") {
                    val scoreA = scoreEntity(30L, ScoreStatus.PENDING)
                    val scoreB = scoreEntity(31L, ScoreStatus.APPROVED)
                    mockMultiScoreQuery(listOf(scoreA, scoreB))
                    mockFileBatchQuery(listOf(fileEntity(2L, scoreA), fileEntity(4L, scoreA)))

                    val result = adapter.findAllByUserIdIn(listOf(userId))

                    result.find { it.scoreId == 30L }?.files?.map { it.fileId } shouldBe listOf(2L, 4L)
                    result.find { it.scoreId == 30L }?.file?.fileId shouldBe 2L
                    result.find { it.scoreId == 31L }?.files shouldBe emptyList()
                    result.find { it.scoreId == 31L }?.file.shouldBeNull()
                }
            }

            When("점수들에 근거 자료가 연결되어 있으면") {
                Then("근거 자료 첨부 파일을 한 번에 조회해 각 근거 자료에 나눠 채운다") {
                    val evidenceA = evidenceEntity(5L)
                    val evidenceB = evidenceEntity(6L)
                    mockMultiScoreQuery(
                        listOf(
                            scoreEntity(30L, ScoreStatus.PENDING, evidence = evidenceA),
                            scoreEntity(31L, ScoreStatus.PENDING, evidence = evidenceB),
                            scoreEntity(32L, ScoreStatus.PENDING),
                        ),
                    )
                    mockFileBatchQuery(emptyList())
                    every { fileJpaRepository.findAllByEvidenceEvidenceIdIn(listOf(5L, 6L)) } returns
                        listOf(evidenceFileEntity(7L, evidenceA))

                    val result = adapter.findAllByUserIdIn(listOf(userId))

                    result
                        .find { it.scoreId == 30L }
                        ?.evidence
                        ?.files
                        ?.map { it.fileId } shouldBe listOf(7L)
                    result.find { it.scoreId == 31L }?.evidence?.files shouldBe emptyList()
                    result.find { it.scoreId == 32L }?.evidence.shouldBeNull()
                    verify(exactly = 1) { fileJpaRepository.findAllByEvidenceEvidenceIdIn(any()) }
                }
            }
        }

        fun calculationTupleOf(
            scoreStatus: ScoreStatus,
            scoreValue: Int?,
        ): Tuple =
            mockk {
                every { get(scoreJpaEntity.user.userId) } returns userId
                every { get(scoreJpaEntity.category.categoryId) } returns categoryId
                every { get(scoreJpaEntity.scoreStatus) } returns scoreStatus
                every { get(scoreJpaEntity.scoreValue) } returns scoreValue
                every { get(scoreJpaEntity.updatedAt) } returns LocalDateTime.of(2026, 9, 1, 0, 0)
            }

        fun mockCalculationRowQuery(
            rows: List<Tuple>,
            categories: List<CategoryJpaEntity>,
        ) {
            val rowQuery = mockk<JPAQuery<Tuple>>()
            every { queryFactory.select(*anyVararg<Expression<*>>()) } returns rowQuery
            every { rowQuery.from(scoreJpaEntity) } returns rowQuery
            every { rowQuery.where(*anyVararg<Predicate>()) } returns rowQuery
            every { rowQuery.fetch() } returns rows

            val categoryQuery = mockk<JPAQuery<CategoryJpaEntity>>()
            every { queryFactory.selectFrom(categoryJpaEntity) } returns categoryQuery
            every { categoryQuery.where(any<Predicate>()) } returns categoryQuery
            every { categoryQuery.fetch() } returns categories
        }

        Given("findCalculationRowsByUserIdIn으로 총점 계산용 점수를 조회할 때") {
            When("userIds가 비어있으면") {
                Then("조회 없이 빈 리스트를 반환한다") {
                    adapter.findCalculationRowsByUserIdIn(emptyList()) shouldBe emptyList()

                    verify(exactly = 0) { queryFactory.select(*anyVararg<Expression<*>>()) }
                }
            }

            When("조회된 점수가 없으면") {
                Then("카테고리 조회 없이 빈 리스트를 반환한다") {
                    mockCalculationRowQuery(emptyList(), emptyList())

                    adapter.findCalculationRowsByUserIdIn(listOf(userId)) shouldBe emptyList()

                    verify(exactly = 0) { queryFactory.selectFrom(categoryJpaEntity) }
                }
            }

            When("점수가 조회되면") {
                Then("계산에 필요한 값과 카테고리를 채워 반환한다") {
                    mockCalculationRowQuery(
                        listOf(
                            calculationTupleOf(ScoreStatus.APPROVED, 900),
                            calculationTupleOf(ScoreStatus.PENDING, null),
                        ),
                        listOf(categoryEntity(isAccumulated = false)),
                    )

                    val result = adapter.findCalculationRowsByUserIdIn(listOf(userId))

                    result.map { it.scoreStatus } shouldBe listOf(ScoreStatus.APPROVED, ScoreStatus.PENDING)
                    result.map { it.scoreValue } shouldBe listOf(900, null)
                    result.map { it.userId }.distinct() shouldBe listOf(userId)
                    result.first().category shouldBe category(isAccumulated = false)
                }

                Then("증빙·첨부 파일을 조인하는 엔티티 조회를 실행하지 않는다") {
                    mockCalculationRowQuery(
                        listOf(calculationTupleOf(ScoreStatus.APPROVED, 900)),
                        listOf(categoryEntity(isAccumulated = false)),
                    )

                    adapter.findCalculationRowsByUserIdIn(listOf(userId))

                    verify(exactly = 0) { queryFactory.selectFrom(scoreJpaEntity) }
                    verify(exactly = 0) { queryFactory.selectFrom(fileJpaEntity) }
                }
            }
        }

        Given("프로젝트별 점수 상태를 조회할 때") {
            Then("프로젝트가 없으면 DB를 조회하지 않는다") {
                adapter.findStatusesByUserIdAndDgProjectIds(userId, emptyList()) shouldBe emptyMap()
                verify(exactly = 0) { queryFactory.select(*anyVararg<Expression<*>>()) }
            }

            Then("중복된 프로젝트 점수에서는 승인 상태를 우선한다") {
                val rows =
                    listOf(
                        mockk<Tuple> {
                            every { get(scoreJpaEntity.dgProjectId) } returns 100L
                            every { get(scoreJpaEntity.scoreStatus) } returns ScoreStatus.APPROVED
                        },
                        mockk<Tuple> {
                            every { get(scoreJpaEntity.dgProjectId) } returns 100L
                            every { get(scoreJpaEntity.scoreStatus) } returns ScoreStatus.REJECTED
                        },
                    )
                val query = mockk<JPAQuery<Tuple>>()
                every { queryFactory.select(*anyVararg<Expression<*>>()) } returns query
                every { query.from(scoreJpaEntity) } returns query
                every { query.where(*anyVararg<Predicate>()) } returns query
                every { query.orderBy(*anyVararg<OrderSpecifier<*>>()) } returns query
                every { query.fetch() } returns rows

                adapter.findStatusesByUserIdAndDgProjectIds(userId, listOf(100L)) shouldBe
                    mapOf(100L to ScoreStatus.APPROVED)
            }
        }

        Given("findByUserIdAndDgProjectId로 조회할 때") {
            When("일치하는 점수가 존재하면") {
                Then("도메인 객체로 변환해 반환한다") {
                    val entity = scoreEntity(40L, ScoreStatus.APPROVED)
                    mockSingleScoreQuery(entity)
                    mockSingleFileQuery(null)

                    val result = adapter.findByUserIdAndDgProjectId(userId, 100L)

                    result?.scoreId shouldBe 40L
                }
            }

            When("일치하는 점수가 없으면") {
                Then("null을 반환한다") {
                    mockSingleScoreQuery(null)

                    adapter.findByUserIdAndDgProjectId(userId, 999L).shouldBeNull()
                }
            }
        }

        Given("findAllByDgProjectId로 조회할 때") {
            When("연결된 점수가 존재하면") {
                Then("각 점수에 첨부 파일을 병합해 반환한다") {
                    val entity = scoreEntity(50L, ScoreStatus.PENDING)
                    mockMultiScoreQuery(listOf(entity))
                    mockFileBatchQuery(listOf(fileEntity(3L, entity)))

                    val result = adapter.findAllByDgProjectId(100L)

                    result.single().scoreId shouldBe 50L
                    result.single().file?.fileId shouldBe 3L
                }
            }

            When("연결된 점수가 없으면") {
                Then("파일 조회 없이 빈 리스트를 반환한다") {
                    mockMultiScoreQuery(emptyList())

                    adapter.findAllByDgProjectId(999L) shouldBe emptyList()
                }
            }
        }

        Given("findByUserIdAndProjectId로 조회할 때") {
            When("일치하는 점수가 존재하면") {
                Then("도메인 객체로 변환해 반환한다") {
                    val entity = scoreEntity(60L, ScoreStatus.APPROVED)
                    mockSingleScoreQuery(entity)
                    mockSingleFileQuery(null)

                    val result = adapter.findByUserIdAndProjectId(userId, 200L)

                    result?.scoreId shouldBe 60L
                }
            }

            When("일치하는 점수가 없으면") {
                Then("null을 반환한다") {
                    mockSingleScoreQuery(null)

                    adapter.findByUserIdAndProjectId(userId, 999L).shouldBeNull()
                }
            }
        }

        Given("unlinkEvidence로 연결을 해제할 때") {
            When("근거 자료 ID를 전달하면") {
                Then("리포지토리의 벌크 UPDATE에 위임한다") {
                    every { scoreJpaRepository.unlinkEvidence(5L) } returns 1

                    adapter.unlinkEvidence(5L)

                    verify(exactly = 1) { scoreJpaRepository.unlinkEvidence(5L) }
                }
            }
        }

        Given("unlinkProject로 연결을 해제할 때") {
            When("프로젝트 ID를 전달하면") {
                Then("리포지토리의 벌크 UPDATE에 위임한다") {
                    every { scoreJpaRepository.unlinkProject(7L) } returns 1

                    adapter.unlinkProject(7L)

                    verify(exactly = 1) { scoreJpaRepository.unlinkProject(7L) }
                }
            }
        }

        /** 목록 조회 시 `where`/`orderBy`에 넘어간 인자를 캡처해 문자열로 보관한다. */
        class CapturedListQuery(
            val where: List<String>,
            val orderBy: List<String>,
        )

        fun captureListQuery(query: SearchPendingScoresQuery): CapturedListQuery {
            var where: List<String> = emptyList()
            var orderBy: List<String> = emptyList()
            val jpaQuery = mockk<JPAQuery<ScoreJpaEntity>>()
            every { queryFactory.selectFrom(scoreJpaEntity) } returns jpaQuery
            every { jpaQuery.join(scoreJpaEntity.user) } returns jpaQuery
            every { jpaQuery.join(scoreJpaEntity.category) } returns jpaQuery
            every { jpaQuery.leftJoin(scoreJpaEntity.evidence) } returns jpaQuery
            every { jpaQuery.fetchJoin() } returns jpaQuery
            // MockK는 vararg 인자를 slot으로 캡처하지 못해 answers에서 배열 인자를 직접 꺼낸다.
            every { jpaQuery.where(*anyVararg<Predicate>()) } answers {
                where = (args[0] as Array<*>).map { it.toString() }
                jpaQuery
            }
            every { jpaQuery.orderBy(*anyVararg<OrderSpecifier<*>>()) } answers {
                orderBy = (args[0] as Array<*>).map { it.toString() }
                jpaQuery
            }
            every { jpaQuery.offset(any()) } returns jpaQuery
            every { jpaQuery.limit(any()) } returns jpaQuery
            every { jpaQuery.fetch() } returns emptyList()

            adapter.findAllPendingBySearchCondition(query)

            return CapturedListQuery(where, orderBy)
        }

        fun captureCountWhere(query: SearchPendingScoresQuery): List<String> {
            var where: List<String> = emptyList()
            val countQuery = mockk<JPAQuery<Long>>()
            every { queryFactory.select(any<Expression<Long>>()) } returns countQuery
            every { countQuery.from(any<EntityPath<*>>()) } returns countQuery
            every { countQuery.join(scoreJpaEntity.user) } returns countQuery
            every { countQuery.join(scoreJpaEntity.category) } returns countQuery
            every { countQuery.where(*anyVararg<Predicate>()) } answers {
                where = (args[0] as Array<*>).map { it.toString() }
                countQuery
            }
            every { countQuery.fetchOne() } returns 0L

            adapter.countPendingBySearchCondition(query)

            return where
        }

        fun pendingQueryOf(
            grade: Int? = null,
            classNumber: Int? = null,
            name: String? = null,
            categoryType: CategoryType? = null,
        ) = SearchPendingScoresQuery(
            grade = grade,
            classNumber = classNumber,
            name = name,
            categoryType = categoryType,
            limit = 20,
            page = 0,
        )

        val pendingCondition = "scoreJpaEntity.scoreStatus = PENDING"
        val toeicCondition =
            "scoreJpaEntity.category.categoryType = TOEIC && scoreJpaEntity.submittedCategoryType is null"

        Given("심사 대기 점수 목록을 검색 조건으로 조회할 때") {
            When("조건에 맞는 점수가 없으면") {
                Then("파일 조회 없이 빈 리스트를 반환한다") {
                    val query = mockk<JPAQuery<ScoreJpaEntity>>()
                    every { queryFactory.selectFrom(scoreJpaEntity) } returns query
                    every { query.join(scoreJpaEntity.user) } returns query
                    every { query.join(scoreJpaEntity.category) } returns query
                    every { query.leftJoin(scoreJpaEntity.evidence) } returns query
                    every { query.fetchJoin() } returns query
                    every { query.where(*anyVararg<Predicate>()) } returns query
                    every { query.orderBy(*anyVararg<OrderSpecifier<*>>()) } returns query
                    every { query.offset(any()) } returns query
                    every { query.limit(any()) } returns query
                    every { query.fetch() } returns emptyList()

                    adapter.findAllPendingBySearchCondition(
                        pendingQueryOf(grade = 1, categoryType = CategoryType.JLPT),
                    ) shouldBe
                        emptyList()

                    verify(exactly = 0) { queryFactory.selectFrom(fileJpaEntity) }
                    verify(exactly = 0) { fileJpaRepository.findAllByEvidenceEvidenceIdIn(any()) }
                }
            }

            When("필터가 없으면") {
                Then("PENDING 조건 1개만 where에 들어간다") {
                    captureListQuery(pendingQueryOf()).where shouldBe listOf(pendingCondition)
                }
            }

            When("학년만 지정하면") {
                Then("학년 조건이 추가된다") {
                    captureListQuery(pendingQueryOf(grade = 1)).where shouldBe
                        listOf(pendingCondition, "scoreJpaEntity.user.userGrade = 1")
                }
            }

            When("반만 지정하면") {
                Then("반 조건이 추가된다") {
                    captureListQuery(pendingQueryOf(classNumber = 2)).where shouldBe
                        listOf(pendingCondition, "scoreJpaEntity.user.userClassNumber = 2")
                }
            }

            When("이름만 지정하면") {
                Then("이름 조건이 추가된다") {
                    captureListQuery(pendingQueryOf(name = "홍길동")).where shouldBe
                        listOf(pendingCondition, "scoreJpaEntity.user.userName = 홍길동")
                }
            }

            When("JLPT 카테고리를 지정하면") {
                Then("submittedCategoryType = JLPT 조건만 추가된다") {
                    captureListQuery(pendingQueryOf(categoryType = CategoryType.JLPT)).where shouldBe
                        listOf(pendingCondition, "scoreJpaEntity.submittedCategoryType = JLPT")
                }
            }

            When("JPT 카테고리를 지정하면") {
                Then("submittedCategoryType = JPT 조건만 추가된다") {
                    captureListQuery(pendingQueryOf(categoryType = CategoryType.JPT)).where shouldBe
                        listOf(pendingCondition, "scoreJpaEntity.submittedCategoryType = JPT")
                }
            }

            When("TOEIC 카테고리를 지정하면") {
                Then("category.categoryType = TOEIC 이고 submittedCategoryType이 null인 조건이 추가된다") {
                    captureListQuery(pendingQueryOf(categoryType = CategoryType.TOEIC)).where shouldBe
                        listOf(pendingCondition, toeicCondition)
                }
            }

            When("AWARD 카테고리를 지정하면") {
                Then("category.categoryType = AWARD 조건만 추가되고 submittedCategoryType 조건은 없다") {
                    val where = captureListQuery(pendingQueryOf(categoryType = CategoryType.AWARD)).where

                    where shouldBe listOf(pendingCondition, "scoreJpaEntity.category.categoryType = AWARD")
                    where.none { it.contains("submittedCategoryType") } shouldBe true
                }
            }

            When("모든 필터를 함께 지정하면") {
                Then("조건이 필터 순서대로 모두 들어간다") {
                    captureListQuery(
                        pendingQueryOf(grade = 1, classNumber = 2, name = "홍길동", categoryType = CategoryType.JLPT),
                    ).where shouldBe
                        listOf(
                            pendingCondition,
                            "scoreJpaEntity.user.userGrade = 1",
                            "scoreJpaEntity.user.userClassNumber = 2",
                            "scoreJpaEntity.user.userName = 홍길동",
                            "scoreJpaEntity.submittedCategoryType = JLPT",
                        )
                }
            }

            When("목록을 정렬하면") {
                Then("updatedAt 내림차순, scoreId 내림차순으로 정렬한다") {
                    captureListQuery(pendingQueryOf()).orderBy shouldBe
                        listOf("scoreJpaEntity.updatedAt DESC", "scoreJpaEntity.scoreId DESC")
                }
            }
        }

        Given("심사 대기 점수 전체 개수를 조회할 때") {
            fun mockCountQuery(result: Long?) {
                val countQuery = mockk<JPAQuery<Long>>()
                every { queryFactory.select(any<Expression<Long>>()) } returns countQuery
                every { countQuery.from(any<EntityPath<*>>()) } returns countQuery
                every { countQuery.join(scoreJpaEntity.user) } returns countQuery
                every { countQuery.join(scoreJpaEntity.category) } returns countQuery
                every { countQuery.where(*anyVararg<Predicate>()) } returns countQuery
                every { countQuery.fetchOne() } returns result
            }

            When("조회 결과가 있으면") {
                Then("건수를 반환한다") {
                    mockCountQuery(7L)

                    adapter.countPendingBySearchCondition(pendingQueryOf()) shouldBe 7L
                }
            }

            When("count 결과가 null이면") {
                Then("0을 반환한다") {
                    mockCountQuery(null)

                    adapter.countPendingBySearchCondition(pendingQueryOf()) shouldBe 0L
                }
            }

            When("필터가 없으면") {
                Then("PENDING 조건 1개만 where에 들어간다") {
                    captureCountWhere(pendingQueryOf()) shouldBe listOf(pendingCondition)
                }
            }

            When("학년·반·이름 필터를 지정하면") {
                Then("각 조건이 where에 들어간다") {
                    captureCountWhere(pendingQueryOf(grade = 1, classNumber = 2, name = "홍길동")) shouldBe
                        listOf(
                            pendingCondition,
                            "scoreJpaEntity.user.userGrade = 1",
                            "scoreJpaEntity.user.userClassNumber = 2",
                            "scoreJpaEntity.user.userName = 홍길동",
                        )
                }
            }

            When("JLPT, JPT 카테고리를 지정하면") {
                Then("submittedCategoryType 조건이 들어간다") {
                    captureCountWhere(pendingQueryOf(categoryType = CategoryType.JLPT)) shouldBe
                        listOf(pendingCondition, "scoreJpaEntity.submittedCategoryType = JLPT")
                    captureCountWhere(pendingQueryOf(categoryType = CategoryType.JPT)) shouldBe
                        listOf(pendingCondition, "scoreJpaEntity.submittedCategoryType = JPT")
                }
            }

            When("TOEIC 카테고리를 지정하면") {
                Then("category.categoryType = TOEIC 이고 submittedCategoryType이 null인 조건이 들어간다") {
                    captureCountWhere(pendingQueryOf(categoryType = CategoryType.TOEIC)) shouldBe
                        listOf(pendingCondition, toeicCondition)
                }
            }

            When("AWARD 카테고리를 지정하면") {
                Then("category.categoryType = AWARD 조건만 들어가고 submittedCategoryType 조건은 없다") {
                    val where = captureCountWhere(pendingQueryOf(categoryType = CategoryType.AWARD))

                    where shouldBe listOf(pendingCondition, "scoreJpaEntity.category.categoryType = AWARD")
                    where.none { it.contains("submittedCategoryType") } shouldBe true
                }
            }
        }

        Given("같은 검색 조건으로 목록과 개수를 조회할 때") {
            val inputs =
                listOf(
                    pendingQueryOf(),
                    pendingQueryOf(grade = 1, classNumber = 2, name = "홍길동"),
                    pendingQueryOf(categoryType = CategoryType.JLPT),
                    pendingQueryOf(categoryType = CategoryType.JPT),
                    pendingQueryOf(categoryType = CategoryType.TOEIC),
                    pendingQueryOf(categoryType = CategoryType.AWARD),
                    pendingQueryOf(grade = 3, name = "김", categoryType = CategoryType.TOEIC),
                )

            When("목록과 개수 쿼리의 where를 각각 캡처하면") {
                Then("모든 입력에서 같은 조건이 들어간다") {
                    inputs.forEach { input ->
                        captureListQuery(input).where shouldBe captureCountWhere(input)
                    }
                }
            }
        }
    })
