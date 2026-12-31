-- 반려 시점의 제출 내용·첨부 파일 메타데이터 스냅샷(JSON 문자열).
--  - 교사용 반려 사례 상세 조회에서 재제출·삭제 이후에도 당시 내용을 보여 주기 위해 보존한다.
--  - 이 컬럼이 생기기 전의 반려 사례는 당시 자료를 복원할 수 없으므로 NULL로 둔다.
--  - 증빙 자료 내용(TEXT)이 들어가므로 MEDIUMTEXT로 둔다.
ALTER TABLE score_rejection_tb ADD COLUMN snapshot MEDIUMTEXT NULL;
