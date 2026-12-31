-- 심사 취소·정정과 오래된 심사 요청 차단(#393).
--  - reviewed_at: 교사가 마지막으로 승인·반려를 결정한 시각이다. updated_at은 학생 수정·재제출에도 바뀌어 결정 시각이 아니다.
--    기존 점수의 결정 시각은 기록된 적이 없으므로 소급 추정하지 않고 NULL로 둔다.
--  - version: 제출·심사 버전이다. 기존 행을 저장할 때마다(학생 수정·재제출, 교사 심사·취소·정정) 1씩 오른다.
--    교사는 화면에서 읽은 상태와 버전을 함께 보내고, 서버는 행 잠금 뒤 값이 다르면 충돌로 거부한다.
ALTER TABLE score_tb
    ADD COLUMN reviewed_at DATETIME(6) NULL,
    ADD COLUMN version     BIGINT      NOT NULL DEFAULT 0;

-- 심사 취소(APPROVED/REJECTED -> PENDING)와 정정(APPROVED <-> REJECTED) 감사 이력.
--  - 첫 심사(PENDING에서의 승인·반려)는 남기지 않는다. 과거 처리자·처리 시각은 소급하지 않는다.
--  - 점수가 삭제되어도 이력을 남기기 위해 score_id, actor_id에 FK를 두지 않는다.
--  - submission_version은 처리 당시 교사가 확인한 score_tb.version이다.
CREATE TABLE score_review_history_tb (
    history_id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    score_id           BIGINT       NOT NULL,
    from_status        VARCHAR(20)  NOT NULL,
    to_status          VARCHAR(20)  NOT NULL,
    actor_id           BIGINT       NOT NULL,
    reason             VARCHAR(500) NOT NULL,
    submission_version BIGINT       NOT NULL,
    created_at         DATETIME(6)  NOT NULL,
    INDEX idx_score_review_history_score_id (score_id)
);
