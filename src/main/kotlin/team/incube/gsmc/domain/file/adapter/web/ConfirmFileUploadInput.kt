package team.incube.gsmc.domain.file.adapter.web

data class ConfirmFileUploadInput(
    val fileKey: String,
    val originalFileName: String,
    val documentType: String? = null,
)
