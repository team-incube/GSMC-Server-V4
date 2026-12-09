@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.file.port.`in`

import team.incube.gsmc.domain.file.File

/**
 * 파일 내려받기용 presigned URL 생성 유스케이스 인터페이스입니다. GraphQL `File.downloadUri` 필드 리졸버가 호출한다.
 */
interface GenerateFileDownloadUrlUseCase {
    /**
     * @param file 내려받을 파일
     * @return 표시용 파일 이름([File.displayName])으로 저장되는 presigned GET URL
     */
    fun execute(file: File): String
}
