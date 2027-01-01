-- 등록 요청이 다시 와도 한 번만 저장하도록 요청 구분 값을 추가 (이슈 #41)
-- 값을 보내지 않은 기록은 NULL 이고, PostgreSQL 은 NULL 을 서로 다른 값으로 보므로 몇 건이든 저장된다.

ALTER TABLE account_record ADD COLUMN import_key VARCHAR(64);

ALTER TABLE account_record ADD CONSTRAINT uk_account_record_member_import_key
    UNIQUE (member_id, import_key);
