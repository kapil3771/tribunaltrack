-- V15 — Financial lifecycle integrity (Patch F).
--
-- The award lifecycle allowed an allocation (disbursement) as soon as the award
-- entered DEPOSIT_PENDING, which recordDeposit also set for a *partial* deposit;
-- and nothing prevented the same claimant being allocated twice from one award.
-- This migration is additive and does not rewrite existing rows.
--
-- A single award disburses to each claimant at most once. Existing installations
-- that already contain duplicate (award_id, claimant_person_id) rows will fail
-- this constraint; reconcile those rows before applying (report, do not auto-repair).

CREATE UNIQUE INDEX uq_allocation_award_claimant
    ON claimant_allocations (award_id, claimant_person_id);
