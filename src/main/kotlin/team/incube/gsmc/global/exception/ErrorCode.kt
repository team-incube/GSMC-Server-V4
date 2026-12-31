package team.incube.gsmc.global.exception

import org.springframework.http.HttpStatus

// code: GraphQL errors[].extensions.code 값 (UNAUTHENTICATED는 GraphQL 관례상 UNAUTHORIZED 대신 사용)
enum class ErrorCode(
    val status: HttpStatus,
    val message: String,
    val code: String,
) {
    // 공통
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다.", "INTERNAL_SERVER_ERROR"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 경로를 찾을 수 없습니다.", "NOT_FOUND"),

    // 인증
    INVALID_OAUTH_STATE(HttpStatus.BAD_REQUEST, "유효하지 않은 OAuth state입니다.", "BAD_REQUEST"),
    OAUTH_TOKEN_EXCHANGE_FAILED(HttpStatus.UNAUTHORIZED, "OAuth 토큰 교환에 실패했습니다.", "UNAUTHENTICATED"),
    OAUTH_USER_INFO_FETCH_FAILED(HttpStatus.UNAUTHORIZED, "OAuth 사용자 정보 조회에 실패했습니다.", "UNAUTHENTICATED"),
    INVALID_REDIRECT_URI(HttpStatus.BAD_REQUEST, "허용되지 않은 리다이렉트 URI입니다.", "BAD_REQUEST"),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 토큰입니다.", "UNAUTHENTICATED"),
    EXPIRED_TOKEN(HttpStatus.UNAUTHORIZED, "만료된 토큰입니다.", "UNAUTHENTICATED"),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 리프레시 토큰입니다.", "UNAUTHENTICATED"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다.", "FORBIDDEN"),

    // 멤버
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다.", "NOT_FOUND"),
    INVALID_PAGE_SIZE(HttpStatus.BAD_REQUEST, "페이지 크기는 1 이상 100 이하이어야 합니다.", "BAD_REQUEST"),
    INVALID_MEMBER_IDS_SIZE(HttpStatus.BAD_REQUEST, "회원 ID는 1개 이상 250개 이하이어야 합니다.", "BAD_REQUEST"),
    DUPLICATE_RESOURCE(HttpStatus.CONFLICT, "데이터 제약 조건을 위반했습니다.", "DUPLICATE_RESOURCE"),

    // 점수
    SCORE_NOT_FOUND(HttpStatus.NOT_FOUND, "점수를 찾을 수 없습니다.", "NOT_FOUND"),
    SCORE_REJECTION_NOT_FOUND(HttpStatus.NOT_FOUND, "반려 사례를 찾을 수 없습니다.", "NOT_FOUND"),
    INVALID_SEARCH_KEYWORD(HttpStatus.BAD_REQUEST, "검색어는 100자 이하이어야 합니다.", "BAD_REQUEST"),
    CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "카테고리를 찾을 수 없습니다.", "NOT_FOUND"),
    INVALID_CATEGORY_TYPE(HttpStatus.BAD_REQUEST, "해당 요청에 사용할 수 없는 카테고리입니다.", "BAD_REQUEST"),
    INVALID_SCORE_VALUE(HttpStatus.BAD_REQUEST, "점수 값이 올바르지 않습니다.", "BAD_REQUEST"),
    SCORE_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 신청한 카테고리입니다.", "CONFLICT"),
    SCORE_NOT_MODIFIABLE(HttpStatus.CONFLICT, "심사중인 점수만 수정할 수 있습니다.", "CONFLICT"),
    SCORE_UNAPPROVED_SUBMISSION_EXISTS(
        HttpStatus.CONFLICT,
        "같은 카테고리에 심사 중이거나 반려된 다른 신청이 있어 승인을 되돌릴 수 없습니다. 그 신청을 먼저 처리해 주세요.",
        "CONFLICT",
    ),
    SCORE_REVIEW_CONFLICT(
        HttpStatus.CONFLICT,
        "다른 처리로 점수 상태나 제출 내용이 바뀌었습니다. 최신 정보를 다시 불러온 뒤 처리해 주세요.",
        "CONFLICT",
    ),
    SCORE_NOT_REVIEWABLE(HttpStatus.CONFLICT, "새 승인으로 대체된 점수는 직접 심사할 수 없습니다.", "CONFLICT"),
    INVALID_SCORE_REVIEW_INPUT(
        HttpStatus.BAD_REQUEST,
        "심사 취소·정정에는 확인한 점수 상태와 버전, 1자 이상 500자 이하의 사유가 필요합니다.",
        "BAD_REQUEST",
    ),
    INVALID_ACADEMIC_SUBJECT(HttpStatus.BAD_REQUEST, "해당 학년·학기·학과에서 입력할 수 없는 과목입니다.", "BAD_REQUEST"),
    ACADEMIC_GRADE_INCOMPLETE(HttpStatus.BAD_REQUEST, "교과성적 입력이 완료되지 않았습니다.", "BAD_REQUEST"),
    ACADEMIC_GRADE_LOCKED(HttpStatus.CONFLICT, "승인된 교과성적은 수정할 수 없습니다.", "CONFLICT"),
    EVIDENCE_DRAFT_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 작성 중인 증빙 초안이 있습니다.", "CONFLICT"),
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "파일을 찾을 수 없습니다.", "NOT_FOUND"),
    INVALID_REJECTION_REASON(HttpStatus.BAD_REQUEST, "거절 사유는 1자 이상 500자 이하여야 합니다.", "BAD_REQUEST"),
    INVALID_FILE_SIZE(HttpStatus.BAD_REQUEST, "파일 크기는 20MB를 초과할 수 없습니다.", "BAD_REQUEST"),
    INVALID_GRADE(HttpStatus.BAD_REQUEST, "학년 범위가 올바르지 않습니다.", "BAD_REQUEST"),
    INVALID_CLASS_NUMBER(HttpStatus.BAD_REQUEST, "반 번호 범위가 올바르지 않습니다.", "BAD_REQUEST"),
    S3_OBJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "S3에서 파일을 찾을 수 없습니다.", "NOT_FOUND"),
    SHEET_GENERATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Sheet 파일 생성에 실패했습니다.", "INTERNAL_SERVER_ERROR"),
    SHEET_UPLOAD_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Sheet 파일 업로드에 실패했습니다.", "INTERNAL_SERVER_ERROR"),
    SHEET_PRESIGNED_URL_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Sheet 다운로드 URL 생성에 실패했습니다.", "INTERNAL_SERVER_ERROR"),
    FILE_ALREADY_CONFIRMED(HttpStatus.CONFLICT, "이미 업로드 확인이 완료된 파일입니다.", "CONFLICT"),
    FILE_LINKED_TO_APPROVED_SCORE(HttpStatus.CONFLICT, "승인된 점수 요청에 연결된 파일은 삭제할 수 없습니다.", "CONFLICT"),
    FILE_LINKED_TO_PROJECT(HttpStatus.CONFLICT, "프로젝트에 첨부된 파일은 삭제할 수 없습니다.", "CONFLICT"),
    EVIDENCE_LINKED_TO_APPROVED_SCORE(HttpStatus.CONFLICT, "승인된 점수 요청에 연결된 증빙자료는 수정하거나 삭제할 수 없습니다.", "CONFLICT"),
    EVIDENCE_NOT_FOUND(HttpStatus.NOT_FOUND, "증빙자료를 찾을 수 없습니다.", "NOT_FOUND"),
    INVALID_EVIDENCE_INPUT(HttpStatus.BAD_REQUEST, "증빙자료 입력값이 올바르지 않습니다.", "BAD_REQUEST"),
    EVIDENCE_ALREADY_CONNECTED(HttpStatus.CONFLICT, "Score에 이미 증빙자료가 연결되어 있습니다.", "CONFLICT"),
    INVALID_DOCUMENT_TYPE(HttpStatus.BAD_REQUEST, "서류 종류는 50자 이하여야 합니다.", "BAD_REQUEST"),
    FILE_ALREADY_LINKED(HttpStatus.CONFLICT, "이미 다른 자료에 연결된 파일입니다.", "CONFLICT"),
    ACTIVITY_DATE_REQUIRED(HttpStatus.BAD_REQUEST, "당해연도 항목은 활동일을 입력해야 합니다.", "BAD_REQUEST"),
    ACTIVITY_DATE_OUT_OF_PERIOD(HttpStatus.BAD_REQUEST, "활동일이 학년별 인정 기간에 포함되지 않습니다.", "BAD_REQUEST"),
    ACTIVITY_PERIOD_UNDEFINED_GRADE(HttpStatus.BAD_REQUEST, "활동 인정 기간이 정의되지 않은 학년입니다.", "BAD_REQUEST"),
    COMPETITION_TYPE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "대회 종류는 수상경력 항목에만 입력할 수 있습니다.", "BAD_REQUEST"),
    INVALID_REVIEW_STATUS(
        HttpStatus.BAD_REQUEST,
        "심사 상태 조건에는 PENDING, APPROVED, REJECTED만 사용할 수 있습니다.",
        "BAD_REQUEST",
    ),
    INVALID_SEARCH_TEXT(HttpStatus.BAD_REQUEST, "이름과 제출 내용 검색어는 100자 이하여야 합니다.", "BAD_REQUEST"),
    INVALID_SCORE_FILES(
        HttpStatus.BAD_REQUEST,
        "증빙 파일은 중복 없이 1개 이상 5개 이하로 입력해야 하며, fileId와 fileIds를 함께 보낼 수 없습니다.",
        "BAD_REQUEST",
    ),

    // 프로젝트 참여
    DATAGSM_PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "DataGSM 프로젝트를 찾을 수 없습니다.", "NOT_FOUND"),
    DATAGSM_PROJECT_NOT_ACTIVE(HttpStatus.BAD_REQUEST, "종료된 프로젝트는 제출할 수 없습니다.", "BAD_REQUEST"),
    DATAGSM_API_CALL_FAILED(HttpStatus.BAD_GATEWAY, "DataGSM 연동에 실패했습니다.", "BAD_GATEWAY"),
    DATAGSM_PROJECT_CACHE_CONTENTION(
        HttpStatus.SERVICE_UNAVAILABLE,
        "변경 알림이 연속으로 발생해 목록을 캐시하지 못했습니다. 잠시 후 다시 시도해 주세요.",
        "SERVICE_UNAVAILABLE",
    ),
    NOT_A_DATAGSM_PROJECT_PARTICIPANT(HttpStatus.BAD_REQUEST, "해당 프로젝트의 참여자가 아닙니다.", "BAD_REQUEST"),
    INVALID_PROJECT_PARTICIPANT_COUNT(HttpStatus.BAD_REQUEST, "프로젝트 참여자는 2인 이상이어야 합니다.", "BAD_REQUEST"),
    PROJECT_PARTICIPATION_ALREADY_SUBMITTED(HttpStatus.CONFLICT, "이미 제출하거나 심사 중인 프로젝트입니다.", "CONFLICT"),

    // 내부 Project
    PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "프로젝트를 찾을 수 없습니다.", "NOT_FOUND"),
    INVALID_PROJECT_INPUT(HttpStatus.BAD_REQUEST, "프로젝트 입력값이 올바르지 않습니다.", "BAD_REQUEST"),
    INVALID_PAGE(HttpStatus.BAD_REQUEST, "페이지 번호는 0 이상이어야 합니다.", "BAD_REQUEST"),

    // 알림
    ALERT_NOT_FOUND(HttpStatus.NOT_FOUND, "알림을 찾을 수 없습니다.", "NOT_FOUND"),
    INVALID_ALERT_PAGE_SIZE(HttpStatus.BAD_REQUEST, "알림 페이지 크기는 1 이상 100 이하이어야 합니다.", "BAD_REQUEST"),
    INVALID_ALERT_CURSOR(HttpStatus.BAD_REQUEST, "알림 커서가 올바르지 않습니다.", "BAD_REQUEST"),

    // 개발자
    INVALID_SCHOOL_INFO(HttpStatus.BAD_REQUEST, "학적 정보(학년·반·번호)가 올바르지 않습니다.", "BAD_REQUEST"),
    USER_HAS_RELATED_DATA(HttpStatus.CONFLICT, "관련 데이터가 있는 사용자는 삭제할 수 없습니다.", "CONFLICT"),

    // 담임 학급
    INVALID_HOMEROOM(HttpStatus.BAD_REQUEST, "담임 학급은 학년과 반을 함께 입력하거나 모두 비워야 합니다.", "BAD_REQUEST"),
    HOMEROOM_ALREADY_ASSIGNED(HttpStatus.CONFLICT, "이미 다른 교사가 담임으로 등록된 학급입니다.", "CONFLICT"),
}
