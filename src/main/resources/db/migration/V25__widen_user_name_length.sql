-- 교사는 DataGSM이 이름을 내려주지 않는 드문 경우 이메일을 user_name으로 대체한다.
-- 기존 VARCHAR(25)는 user_email(VARCHAR 100)보다 짧아 긴 이메일에서 저장이 실패할 수 있어 동일한 길이로 맞춘다.
ALTER TABLE user_tb
    MODIFY COLUMN user_name VARCHAR(100) NOT NULL;
