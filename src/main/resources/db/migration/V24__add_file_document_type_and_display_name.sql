-- 증빙 파일의 서류 종류와 표시용 파일명을 저장한다.
--  - document_type: 학생이 업로드할 때 고르거나 입력한 서류 종류 (예: 성적표). 입력하지 않으면 NULL.
--  - file_display_name: 점수를 제출할 때 만드는 `카테고리_서류종류_학번.확장자`. 제출 전이면 NULL이고
--    화면에는 원본 파일명을 보여준다.
ALTER TABLE file_tb
    ADD COLUMN document_type     VARCHAR(50)  NULL,
    ADD COLUMN file_display_name VARCHAR(255) NULL;

-- 이미 점수에 연결된 기존 파일은 서류 종류가 없으므로 `카테고리_증빙_학번.확장자`로 채운다.
--  - 카테고리 이름은 한글명이며, JLPT·JPT는 TOEIC과 카테고리 행을 공유하므로 신청 당시 시험 종류를 쓴다.
--  - 학번은 학년·반·두 자리 번호다. 학적 정보가 없는 사용자는 CONCAT 결과가 NULL이 되어 원본 파일명을 보여준다.
--  - 확장자는 원본 파일명의 마지막 `.` 뒤 영숫자 1~10자만 쓴다.
--  - 카테고리 한글명의 공백(예: 프로젝트 참여)은 애플리케이션 규칙과 같게 `-`로 바꾼다.

-- 1) 점수에 직접 첨부한 파일
UPDATE file_tb f
    JOIN score_tb s ON s.score_id = f.score_id
    JOIN category_tb c ON c.category_id = s.category_id
    JOIN user_tb u ON u.user_id = s.user_id
SET f.file_display_name = CONCAT(
        REPLACE(COALESCE(s.submitted_category_type, c.category_korean_name), ' ', '-'),
        '_증빙_',
        u.user_grade, u.user_class_number, LPAD(u.user_number, 2, '0'),
        IF(f.file_original_name REGEXP '\\.[A-Za-z0-9]{1,10}$',
           CONCAT('.', LOWER(SUBSTRING_INDEX(f.file_original_name, '.', -1))),
           ''))
WHERE f.file_display_name IS NULL;

-- 2) 점수의 증빙자료에 첨부한 파일
UPDATE file_tb f
    JOIN score_tb s ON s.evidence_id = f.evidence_id
    JOIN category_tb c ON c.category_id = s.category_id
    JOIN user_tb u ON u.user_id = s.user_id
SET f.file_display_name = CONCAT(
        REPLACE(COALESCE(s.submitted_category_type, c.category_korean_name), ' ', '-'),
        '_증빙_',
        u.user_grade, u.user_class_number, LPAD(u.user_number, 2, '0'),
        IF(f.file_original_name REGEXP '\\.[A-Za-z0-9]{1,10}$',
           CONCAT('.', LOWER(SUBSTRING_INDEX(f.file_original_name, '.', -1))),
           ''))
WHERE f.file_display_name IS NULL;
