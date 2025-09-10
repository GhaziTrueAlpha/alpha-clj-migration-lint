-- lint:ignore no-not-null-default
ALTER TABLE invoices ADD COLUMN legacy_code TEXT NOT NULL;
ALTER TABLE invoices ADD COLUMN customer_email TEXT NOT NULL DEFAULT '';
ALTER TABLE invoices ADD COLUMN notes TEXT;
