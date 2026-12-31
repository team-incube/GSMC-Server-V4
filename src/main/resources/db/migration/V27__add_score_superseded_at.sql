-- 비누적 카테고리에서 새 점수가 승인될 때 기존 승인 점수를 지우지 않고 score_status = 'SUPERSEDED'로 보존한다(#392).
--  - superseded_at은 새 승인에 밀려난 시각이다. 새 승인이 취소(PENDING)되거나 반려되면 가장 최근에 밀려난 점수를
--    다시 APPROVED로 복구하는 기준으로 쓴다. A→B→C 순으로 승인됐다면 C 취소 시 B, 이어서 B 취소 시 A가 복구된다.
--  - SUPERSEDED 점수는 score_unique_slot_tb 슬롯을 점유하지 않는다. 복구될 때 APPROVED 슬롯을 다시 점유하므로
--    비누적 카테고리의 승인(인정) 점수는 계속 최대 1건이다.
--  - SUPERSEDED 점수의 직접 첨부 파일과 증빙은 삭제 작업(file_storage_deletion_task_tb)을 예약하지 않고 보존한다.
--  - score_status는 VARCHAR(20)이라 새 상태값을 위한 DDL은 필요 없다.
--  - 이 마이그레이션 전에 승인 교체로 이미 삭제된 점수 행과 파일 행, 스토리지 객체는 복구할 수 없다.
ALTER TABLE score_tb
    ADD COLUMN superseded_at DATETIME(6) NULL;
