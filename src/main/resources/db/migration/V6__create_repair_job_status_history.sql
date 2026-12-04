-- R6.9: Persist an append-only audit trail for RepairJob status changes.
CREATE TABLE repair_job_status_history (
    id UUID PRIMARY KEY,
    repair_job_id UUID NOT NULL,
    previous_status VARCHAR(50),
    new_status VARCHAR(50) NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_repair_job_status_history_job
        FOREIGN KEY (repair_job_id) REFERENCES repair_jobs (id)
);

CREATE INDEX idx_repair_job_status_history_job_changed_at
    ON repair_job_status_history (repair_job_id, changed_at, id);

-- Existing jobs receive a baseline snapshot. Earlier transitions cannot be
-- reconstructed because R6.8 did not persist historical status changes.
INSERT INTO repair_job_status_history (
    id,
    repair_job_id,
    previous_status,
    new_status,
    changed_at
)
SELECT
    gen_random_uuid(),
    repair_jobs.id,
    NULL,
    repair_jobs.status,
    repair_jobs.updated_at
FROM repair_jobs;
