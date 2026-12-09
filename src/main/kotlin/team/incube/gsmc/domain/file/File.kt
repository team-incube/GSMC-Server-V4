package team.incube.gsmc.domain.file

/** 업로드 파일의 최대 허용 크기(byte). presigned URL 발급, 업로드 확인 양쪽에서 공통으로 사용한다. */
const val MAX_FILE_SIZE_BYTES = 20L * 1024 * 1024

/**
 * 업로드 파일 도메인 모델
 *
 * 인프라 의존성 없는 순수 도메인 객체로, 서비스 계층의 비즈니스 로직이 이 객체를 통해 파일을 다룬다.
 * DB 연동이 필요한 경우 [team.incube.gsmc.domain.file.adapter.out.persistence.entity.FileJpaEntity]로 변환한다.
 *
 * @param fileId 파일 고유 식별자
 * @param userId 파일을 업로드한 사용자 ID
 * @param fileKey 파일이 저장된 S3 객체 key. 실제 접근 가능한 URL이 아니며,
 * GraphQL 응답 시점에 presigned GET URL(`File.uri`)로 변환된다.
 * @param fileOriginalName 사용자가 업로드한 원본 파일명
 * @param fileStoredName 서버에 저장된 파일명
 * @param documentType 학생이 업로드할 때 고른 서류 종류 (예: 성적표), 입력하지 않았으면 null
 * @param fileDisplayName 점수 제출 시 만든 표시용 파일명(`카테고리_서류종류_학번.확장자`), 아직 제출 전이면 null
 */
data class File(
    val fileId: Long,
    val userId: Long,
    val fileKey: String,
    val fileOriginalName: String,
    val fileStoredName: String,
    val scoreId: Long? = null,
    val evidenceId: Long? = null,
    val documentType: String? = null,
    val fileDisplayName: String? = null,
) {
    val id: Long
        get() = fileId

    val originalName: String
        get() = fileOriginalName

    /** 화면에 보여줄 파일명. 점수 제출 전이라 표시용 파일명이 없으면 원본 파일명을 쓴다. */
    val displayName: String
        get() = fileDisplayName ?: fileOriginalName
}
