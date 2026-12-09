ALTER TABLE candidates ADD COLUMN achievements_json TEXT;
ALTER TABLE candidates ADD COLUMN preferred_job_roles_json TEXT;
ALTER TABLE candidates ADD COLUMN preferred_locations_json TEXT;
ALTER TABLE candidates ADD COLUMN expected_salary DECIMAL(14, 2);
ALTER TABLE candidates ADD COLUMN career_interests TEXT;

ALTER TABLE recruiters
    ADD COLUMN company_email VARCHAR(254);

CREATE TABLE notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT NOT NULL,
    type VARCHAR(50) NOT NULL,
    title VARCHAR(180) NOT NULL,
    message TEXT NOT NULL,
    target_path VARCHAR(500),
    read_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_notifications_recipient_created (recipient_id, created_at),
    INDEX idx_notifications_recipient_read (recipient_id, read_at),
    CONSTRAINT fk_notifications_recipient
        FOREIGN KEY (recipient_id) REFERENCES users (id)
);
