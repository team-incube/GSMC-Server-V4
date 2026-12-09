package team.incube.gsmc.domain.file.port.out

import team.incube.gsmc.domain.file.PresignedUpload
import java.time.Duration

/**
 * 오브젝트 스토리지(S3) 연동을 추상화하는 아웃바운드 포트 인터페이스입니다.
 */
interface FileStoragePort {
    companion object {
        /**
         * 다운로드용 presigned URL의 서명 유효 기간. 이 URL을 캐싱하는 쪽([FileAccessUrlCachePort] 구현체)은
         * 캐시 TTL을 반드시 이 값보다 짧게 잡아, 캐시에서 꺼낸 URL이 이미 만료된 상태가 되지 않도록 한다.
         */
        val DOWNLOAD_URL_TTL: Duration = Duration.ofHours(1)
    }

    /**
     * 업로드용 presigned URL을 발급한다. 클라이언트는 이 URL로 오브젝트 스토리지에 직접 PUT한다.
     * [fileSize]가 서명에 포함되어, 클라이언트는 반드시 이 값과 일치하는 Content-Length로만
     * 업로드할 수 있다.
     *
     * @param key 업로드될 객체의 key
     * @param contentType 업로드될 파일의 MIME 타입
     * @param fileSize 업로드될 파일의 크기(byte)
     * @return presigned URL과 만료 시각
     */
    fun createPresignedUploadUrl(
        key: String,
        contentType: String,
        fileSize: Long,
    ): PresignedUpload

    /**
     * 다운로드(조회)용 presigned URL을 발급한다. 호출할 때마다 새로 발급되며 [DOWNLOAD_URL_TTL] 동안 유효하다.
     *
     * @param key 조회할 객체의 key
     * @return presigned URL
     */
    fun createPresignedDownloadUrl(key: String): String

    /**
     * 내려받기용 presigned URL을 발급한다. 응답에 `Content-Disposition: attachment`와 [fileName]을 지정해
     * 브라우저가 이 이름으로 저장하게 한다. [DOWNLOAD_URL_TTL] 동안 유효하다.
     *
     * @param key 내려받을 객체의 key
     * @param fileName 저장될 파일 이름
     * @return presigned URL
     */
    fun createPresignedAttachmentUrl(
        key: String,
        fileName: String,
    ): String

    /**
     * 객체의 크기를 조회한다.
     *
     * @param key 조회할 객체의 key
     * @return 객체 크기(byte), 해당 key의 객체가 없으면 null
     */
    fun getObjectSize(key: String): Long?

    /**
     * 객체를 삭제한다. 이미 없는 key여도 성공으로 끝나야 한다(삭제 작업 재처리의 멱등성 전제).
     *
     * @param key 삭제할 객체의 key
     */
    fun deleteObject(key: String)
}
