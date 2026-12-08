-- 점수 반려 사례 이력.
--  - 반려될 때마다 한 행을 남긴다. 학생이 반려된 점수를 수정해 다시 제출하거나 삭제해도 사례는 남는다.
--  - 교사가 내년 운영 안내 자료를 만드는 용도라 학생 식별 정보(user_id 등)는 저장하지 않는다.
--  - score_id는 원본 점수 추적용이다. 점수가 삭제되어도 사례를 남기기 위해 FK를 두지 않는다.
--  - category_type, category_korean_name은 표시용 값의 스냅샷이다. JLPT·JPT는 신청 당시 시험 종류로 저장한다.
CREATE TABLE score_rejection_tb (
    rejection_id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    score_id             BIGINT       NULL,
    category_type        VARCHAR(30)  NOT NULL,
    category_korean_name VARCHAR(50)  NOT NULL,
    activity_name        VARCHAR(255) NULL,
    rejection_reason     VARCHAR(500) NOT NULL,
    rejected_at          DATETIME(6)  NOT NULL,
    INDEX idx_score_rejection_rejected_at (rejected_at),
    INDEX idx_score_rejection_category_type_rejected_at (category_type, rejected_at),
    INDEX idx_score_rejection_score_id (score_id)
);

-- 현재 반려 상태인 점수를 사례로 옮긴다. 반려 일시는 점수의 마지막 수정 일시로 본다.
INSERT INTO score_rejection_tb (score_id, category_type, category_korean_name, activity_name, rejection_reason, rejected_at)
SELECT s.score_id,
       COALESCE(s.submitted_category_type, c.category_type),
       COALESCE(s.submitted_category_type, c.category_korean_name),
       s.activity_name,
       s.rejection_reason,
       s.updated_at
FROM score_tb s
         JOIN category_tb c ON c.category_id = s.category_id
WHERE s.score_status = 'REJECTED'
  AND s.rejection_reason IS NOT NULL;
