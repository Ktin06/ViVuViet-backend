-- =============================================================================
-- V8: Sprint 3 - Extend trip_incidents with Admin handling & resolution fields
-- =============================================================================

ALTER TABLE trip_incidents
    ADD COLUMN assigned_to      UUID          REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN planned_action   VARCHAR(255),
    ADD COLUMN handling_note    VARCHAR(1000),
    ADD COLUMN started_at       TIMESTAMPTZ,
    ADD COLUMN actual_action    VARCHAR(255),
    ADD COLUMN resolution_note  VARCHAR(2000),
    ADD COLUMN resolved_by      UUID          REFERENCES users(id) ON DELETE SET NULL;

CREATE INDEX ix_trip_incidents_assigned_to ON trip_incidents (assigned_to, status);
