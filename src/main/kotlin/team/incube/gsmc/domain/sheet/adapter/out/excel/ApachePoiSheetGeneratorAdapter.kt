package team.incube.gsmc.domain.sheet.adapter.out.excel

import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.ss.usermodel.VerticalAlignment
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.sheet.SHEET_CATEGORY_TYPES
import team.incube.gsmc.domain.sheet.ScoreSheetRow
import team.incube.gsmc.domain.sheet.port.out.SheetGeneratorPort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.adapter.Adapter
import team.incube.gsmc.global.exception.ErrorCode
import team.incube.gsmc.global.exception.GsmcException
import java.io.ByteArrayOutputStream

private val CATEGORY_HEADERS =
    mapOf(
        CategoryType.CERTIFICATE to "자격증",
        CategoryType.TOPCIT to "TOPCIT",
        CategoryType.TOEIC to "어학(TOEIC·JLPT·JPT)",
        CategoryType.READ_A_THON to "독서마라톤",
        CategoryType.VOLUNTEER to "봉사활동",
        CategoryType.PROJECT_PARTICIPATION to "프로젝트 참여",
        CategoryType.AWARD to "수상경력",
        CategoryType.ACADEMIC_GRADE to "교과성적",
        CategoryType.EXTERNAL_ACTIVITY to "외부활동",
        CategoryType.NCS to "직업기초능력평가",
        CategoryType.NEWRROW_SCHOOL to "뉴로우스쿨참여",
    )

private val HEADERS =
    listOf("학년", "반", "번호", "이름") + SHEET_CATEGORY_TYPES.map { CATEGORY_HEADERS.getValue(it) } + "총점"

@Adapter(direction = PortDirection.OUTBOUND)
class ApachePoiSheetGeneratorAdapter : SheetGeneratorPort {
    override fun generate(
        rows: List<ScoreSheetRow>,
        sheetName: String,
    ): ByteArray =
        try {
            ByteArrayOutputStream().use { output ->
                XSSFWorkbook().use { workbook ->
                    val sheet = workbook.createSheet(sheetName.take(31))
                    val headerStyle =
                        workbook.createCellStyle().apply {
                            alignment = HorizontalAlignment.CENTER
                            verticalAlignment = VerticalAlignment.CENTER
                            setFont(workbook.createFont().apply { bold = true })
                        }
                    val headerRow = sheet.createRow(0)
                    HEADERS.forEachIndexed { index, header ->
                        headerRow.createCell(index).apply {
                            setCellValue(header)
                            cellStyle = headerStyle
                        }
                    }

                    rows.forEachIndexed { rowIndex, row ->
                        val dataRow = sheet.createRow(rowIndex + 1)
                        dataRow.createCell(0).setCellValue(row.grade.toDouble())
                        dataRow.createCell(1).setCellValue(row.classNumber.toDouble())
                        dataRow.createCell(2).setCellValue(row.number.toDouble())
                        dataRow.createCell(3).apply {
                            setCellType(CellType.STRING)
                            setCellValue(row.name)
                        }
                        SHEET_CATEGORY_TYPES.forEachIndexed { index, categoryType ->
                            // 학년상 집계 제외 영역은 0점과 구분되도록 빈 칸으로 둔다
                            row.categoryScores[categoryType]?.let {
                                dataRow
                                    .createCell(
                                        4 + index,
                                    ).setCellValue(it.toDouble())
                            }
                        }
                        dataRow.createCell(HEADERS.lastIndex).setCellValue(row.totalScore.toDouble())
                    }

                    HEADERS.indices.forEach { index ->
                        sheet.autoSizeColumn(index)
                        sheet.setColumnWidth(index, (sheet.getColumnWidth(index) + 512).coerceAtMost(255 * 256))
                    }
                    workbook.write(output)
                }
                output.toByteArray()
            }
        } catch (_: Exception) {
            throw GsmcException(ErrorCode.SHEET_GENERATION_FAILED)
        }
}
