package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.compensation.domain.repository.AwardWorkspaceRecords;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** The enclosing application transaction and existing award/case locks serialize appends. */
@Repository
public class AwardWorkspaceRecordsAdapter implements AwardWorkspaceRecords {
    private final JdbcTemplate jdbc;
    public AwardWorkspaceRecordsAdapter(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public void appendDraft(Draft d) {
        jdbc.update("""
            insert into award_draft_history(award_id,revision,computation_id,basis,principal_amount,reasons,recorded_by)
            values(?,?,?,?,?,?,?)
            """,d.awardId(),d.revision(),d.computationId(),d.basis(),d.principalAmount(),d.reasons(),d.recordedBy());
    }
    public Review appendReview(Review r) {
        Long id=jdbc.queryForObject("""
            insert into award_reviews(award_id,draft_revision,computation_id,decision,review_note,assumptions_decision,
              interest_amount,interest_explanation,order_document_id,order_version_number,order_content_hash,reviewed_by)
            values(?,?,?,?,?,?,?,?,?,?,?,?) returning id
            """,Long.class,r.awardId(),r.draftRevision(),r.computationId(),r.decision(),r.reviewNote(),r.assumptionsDecision(),
                r.interestAmount(),r.interestExplanation(),r.orderDocumentId(),r.orderVersionNumber(),r.orderContentHash(),r.reviewedBy());
        return reviews(r.awardId()).stream().filter(v -> id.equals(v.id())).findFirst().orElseThrow();
    }
    public List<Draft> drafts(Long id) {
        return jdbc.query("select * from award_draft_history where award_id=? order by revision",(r,n) -> new Draft(
                r.getLong("id"),id,r.getInt("revision"),r.getLong("computation_id"),r.getString("basis"),
                r.getBigDecimal("principal_amount"),r.getString("reasons"),r.getLong("recorded_by"),r.getTimestamp("recorded_at").toInstant()),id);
    }
    public List<Review> reviews(Long id) {
        return jdbc.query("select * from award_reviews where award_id=? order by id",(r,n) -> new Review(
                r.getLong("id"),id,r.getInt("draft_revision"),r.getLong("computation_id"),r.getString("decision"),
                r.getString("review_note"),r.getString("assumptions_decision"),r.getBigDecimal("interest_amount"),r.getString("interest_explanation"),
                r.getObject("order_document_id",Long.class),r.getObject("order_version_number",Integer.class),r.getString("order_content_hash"),
                r.getLong("reviewed_by"),r.getTimestamp("reviewed_at").toInstant()),id);
    }
    public void appendDeposit(DepositEntry e) {
        jdbc.update("insert into award_deposit_entries(award_id,amount,deposited_on,recorded_by) values(?,?,?,?)",
                e.awardId(),e.amount(),e.depositedOn(),e.recordedBy());
    }
    public List<DepositEntry> deposits(Long id) {
        return jdbc.query("select * from award_deposit_entries where award_id=? order by id",(r,n) -> new DepositEntry(
                r.getLong("id"),id,r.getBigDecimal("amount"),r.getDate("deposited_on").toLocalDate(),
                r.getLong("recorded_by"),r.getTimestamp("recorded_at").toInstant()),id);
    }
}
