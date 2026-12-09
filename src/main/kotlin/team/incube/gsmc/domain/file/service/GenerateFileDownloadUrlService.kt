package team.incube.gsmc.domain.file.service

import team.incube.gsmc.domain.file.File
import team.incube.gsmc.domain.file.port.`in`.GenerateFileDownloadUrlUseCase
import team.incube.gsmc.domain.file.port.out.FileAccessUrlCachePort
import team.incube.gsmc.domain.file.port.out.FileStoragePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port

/**
 * 파일 내려받기용 presigned URL 생성 유스케이스 구현 클래스입니다.
 * 브라우저가 표시용 파일 이름으로 저장하도록 `Content-Disposition`을 지정한 URL을 발급하고,
 * 파일 이름별로 캐싱해 이름이 바뀌면 새 URL을 발급합니다.
 */
@Port(direction = PortDirection.INBOUND)
class GenerateFileDownloadUrlService(
    private val fileStoragePort: FileStoragePort,
    private val fileAccessUrlCachePort: FileAccessUrlCachePort,
) : GenerateFileDownloadUrlUseCase {
    override fun execute(file: File): String {
        val fileName = file.displayName
        return fileAccessUrlCachePort.findAttachment(file.fileKey, fileName)
            ?: fileStoragePort
                .createPresignedAttachmentUrl(file.fileKey, fileName)
                .also { fileAccessUrlCachePort.saveAttachment(file.fileKey, fileName, it) }
    }
}
