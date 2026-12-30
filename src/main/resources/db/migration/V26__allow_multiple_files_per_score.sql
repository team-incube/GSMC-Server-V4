-- 점수 하나에 증빙 파일을 최대 5개까지 첨부할 수 있게 하기 위해, 점수당 파일을 1건으로 강제하던
-- uk_file_score(V10)를 제거한다. 최대 개수는 애플리케이션(ScoreFiles.MAX_COUNT)에서 검증한다.
--
-- MySQL은 FK(fk_file_score)에 쓸 수 있는 인덱스가 생기면 FK용으로 자동 생성한 인덱스를 지우므로,
-- V10 이후에는 uk_file_score가 FK를 받치는 유일한 인덱스일 수 있다. 그대로 지우면 FK 인덱스로
-- 사용 중이라는 오류가 나므로, 일반 인덱스를 먼저 만든 뒤 유니크 제약을 제거한다.
CREATE INDEX idx_file_score_id ON file_tb (score_id);

ALTER TABLE file_tb
    DROP INDEX uk_file_score;
