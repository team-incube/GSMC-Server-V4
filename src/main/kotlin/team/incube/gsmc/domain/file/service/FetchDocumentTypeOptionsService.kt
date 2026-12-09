package team.incube.gsmc.domain.file.service

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.file.DocumentTypeOptions
import team.incube.gsmc.domain.file.port.`in`.FetchDocumentTypeOptionsUseCase
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.port.Port

/**
 * 카테고리별 증빙 서류 종류 선택지 조회 유스케이스 구현 클래스입니다.
 */
@Port(direction = PortDirection.INBOUND)
class FetchDocumentTypeOptionsService : FetchDocumentTypeOptionsUseCase {
    override fun execute(categoryType: CategoryType): List<String> = DocumentTypeOptions.of(categoryType)
}
