ALTER TABLE audit_logs ADD COLUMN target_type VARCHAR(30);
ALTER TABLE audit_logs ADD COLUMN target_id   VARCHAR(64);
CREATE INDEX idx_audit_target ON audit_logs (target_type, target_id, occurred_at DESC);
