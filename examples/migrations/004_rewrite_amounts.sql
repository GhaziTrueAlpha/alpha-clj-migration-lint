ALTER TABLE invoices ALTER COLUMN total_cents TYPE NUMERIC(14, 2);
ALTER TABLE invoices DROP COLUMN legacy_code;
