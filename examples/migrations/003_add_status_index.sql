CREATE INDEX idx_invoices_status ON invoices (status);
ALTER TABLE invoices ADD CONSTRAINT invoices_total_positive CHECK (total_cents > 0);
