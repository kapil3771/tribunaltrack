-- V1 — Sprint 1 baseline.
--
-- Establishes the Flyway migration history for the TribunalTrack schema
-- (Blueprint checklist §1: Flyway-managed schema, ddl-auto disabled).
--
-- Sprint 1 delivers the project foundation only — no business entities exist
-- yet, so no domain tables are created here. Bounded-context tables (identity,
-- caseregistry, forms, workflow, compensation, documents, audit, reference) are
-- introduced by their own versioned migrations in later sprints. This script
-- exists so the schema-history table is initialised from an explicit V1 rather
-- than an implicit baseline.

DO $$
BEGIN
    RAISE NOTICE 'TribunalTrack schema baseline (V1) applied.';
END $$;
