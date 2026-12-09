-- 교사의 담임 학급(학년·반)을 저장한다.
--  - 교사가 담임 학급 입력 화면에서 응답하면 행이 생긴다. 행이 없으면 아직 응답하지 않은 교사다.
--  - 담임이 아니거나 입력을 건너뛴 교사는 grade·class_number가 모두 NULL이다.
--  - 한 학급에는 담임이 한 명만 등록될 수 있다. MySQL UNIQUE는 NULL을 서로 다른 값으로 보므로
--    담임이 아닌 교사(NULL, NULL)는 여러 명이어도 제약에 걸리지 않는다.
--  - 교사 계정이 삭제되면 담임 정보도 함께 지운다.
CREATE TABLE homeroom_tb (
    user_id      BIGINT NOT NULL PRIMARY KEY,
    grade        INT    NULL,
    class_number INT    NULL,
    CONSTRAINT uk_homeroom_grade_class_number UNIQUE (grade, class_number),
    CONSTRAINT fk_homeroom_user FOREIGN KEY (user_id) REFERENCES user_tb (user_id) ON DELETE CASCADE
);
