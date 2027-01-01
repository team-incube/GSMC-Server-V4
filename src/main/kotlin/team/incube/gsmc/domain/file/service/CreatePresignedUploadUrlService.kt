package team.incube.gsmc.domain.file.service

import team.incube.gsmc.domain.file.FileDisplayName
import team.incube.gsmc.domain.file.MAX_FILE_SIZE_BYTES
import team.incube.gsmc.domain.file.PresignedUpload
import team.incube.gsmc.domain.file.port.`in`.CreatePresignedUploadUrlUseCase
import team.incube.gsmc.domain.file.port.out.FileStoragePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import team.incube.gsmc.global.util.MemberUtil
import java.util.UUID

/**
 * 파일 업로드용 presigned URL 발급 유스케이스 구현 클래스입니다.
 * [CreatePresignedUploadUrlUseCase]를 구현하며, DB에는 아무것도 기록하지 않습니다.
 * 발급하는 key는 `file/{userId}/{UUID}.{확장자}` 형식이며, 업로드 확인 시 key 접두사로 소유권을 검증합니다.
 * 파일 주소만 보고 학생을 알 수 없도록 원본 파일 이름은 key에 넣지 않습니다. 원본 이름은 업로드 확인 때 따로 저장합니다.
 * 확장자가 영문·숫자 10자 이하가 아니면 확장자 없이 `file/{userId}/{UUID}`로 발급합니다.
 */
@Port(direction = PortDirection.INBOUND)
class CreatePresignedUploadUrlService(
    private val fileStoragePort: FileStoragePort,
    private val memberUtil: MemberUtil,
) : CreatePresignedUploadUrlUseCase {
    override fun execute(
        fileName: String,
        fileSize: Long,
        contentType: String,
    ): PresignedUpload {
        if (fileSize > MAX_FILE_SIZE_BYTES) throw GsmcException(ErrorCode.INVALID_FILE_SIZE)

        val extension = FileDisplayName.extensionOf(fileName)?.let { ".$it" }.orEmpty()
        val key = "file/${memberUtil.getCurrentUserId()}/${UUID.randomUUID()}$extension"
        return fileStoragePort.createPresignedUploadUrl(key, contentType, fileSize)
    }
}
