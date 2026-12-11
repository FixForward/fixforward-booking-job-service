-- R6.14: Technician completion report, itemised parts/cost and customer confirmation.
CREATE TABLE repair_completion_reports (
    id UUID PRIMARY KEY,
    repair_job_id UUID NOT NULL UNIQUE,
    technician_id UUID NOT NULL,
    work_performed VARCHAR(5000) NOT NULL,
    repair_cost NUMERIC(12,2) NOT NULL CHECK (repair_cost >= 0),
    currency VARCHAR(3) NOT NULL,
    warranty_applicable BOOLEAN NOT NULL DEFAULT FALSE,
    warranty_months INTEGER,
    warranty_terms VARCHAR(2000),
    submitted_at TIMESTAMPTZ NOT NULL,
    customer_confirmed_at TIMESTAMPTZ,
    confirmed_by_customer_id UUID,
    customer_confirmation_notes VARCHAR(1000),
    CONSTRAINT fk_completion_report_repair_job
        FOREIGN KEY (repair_job_id) REFERENCES repair_jobs(id),
    CONSTRAINT ck_completion_warranty_months
        CHECK ((warranty_applicable = FALSE AND warranty_months IS NULL)
            OR (warranty_applicable = TRUE AND warranty_months > 0))
);

CREATE TABLE repair_completion_parts (
    completion_report_id UUID NOT NULL,
    part_order INTEGER NOT NULL,
    part_name VARCHAR(200) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    unit_cost NUMERIC(12,2) NOT NULL CHECK (unit_cost >= 0),
    PRIMARY KEY (completion_report_id, part_order),
    CONSTRAINT fk_completion_parts_report
        FOREIGN KEY (completion_report_id) REFERENCES repair_completion_reports(id) ON DELETE CASCADE
);

CREATE INDEX idx_completion_reports_repair_job ON repair_completion_reports(repair_job_id);
