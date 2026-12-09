@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.file.port.`in`

import team.incube.gsmc.domain.category.CategoryType

/**
 * 카테고리별 증빙 서류 종류 선택지 조회 유스케이스 인터페이스입니다.
 */
interface FetchDocumentTypeOptionsUseCase {
    /**
     * @param categoryType 카테고리 유형
     * @return 서류 종류 선택지, 정해진 선택지가 없으면 빈 목록
     */
    fun execute(categoryType: CategoryType): List<String>
}
