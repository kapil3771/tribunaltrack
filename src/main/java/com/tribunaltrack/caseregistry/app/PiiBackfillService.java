package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.shared.security.pii.PiiCipher;
import com.tribunaltrack.shared.security.pii.PiiContexts;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-off migration of legacy plaintext person PII to application-encrypted
 * ciphertext (SEC-001). Values are read raw, encrypted with the same per-field
 * context as the JPA converters, and written back only when not already encrypted,
 * so the operation is idempotent and safe to re-run.
 *
 * <p><strong>Prerequisites:</strong> the database must be backed up, and the same
 * key that will be used at runtime must be configured. The migration runs in a
 * single transaction; a failure rolls the whole batch back. This is a data
 * migration utility, not a substitute for a DBA-reviewed production runbook.
 */
@Service
public class PiiBackfillService {

    private static final Logger log = LoggerFactory.getLogger(PiiBackfillService.class);

    /** Column → AAD context. Fixed internal map; never built from user input. */
    private static final Map<String, String> PERSON_COLUMNS = new LinkedHashMap<>();

    static {
        PERSON_COLUMNS.put("aadhaar_number", PiiContexts.PERSON_AADHAAR);
        PERSON_COLUMNS.put("pan_number", PiiContexts.PERSON_PAN);
        PERSON_COLUMNS.put("mobile_number", PiiContexts.PERSON_MOBILE);
        PERSON_COLUMNS.put("email", PiiContexts.PERSON_EMAIL);
        PERSON_COLUMNS.put("address", PiiContexts.PERSON_ADDRESS);
    }

    private final JdbcTemplate jdbc;
    private final PiiCipher cipher;

    public PiiBackfillService(JdbcTemplate jdbc, PiiCipher cipher) {
        this.jdbc = jdbc;
        this.cipher = cipher;
    }

    /**
     * Encrypts every legacy plaintext PII value on {@code persons}.
     *
     * @return the number of column values converted
     */
    @Transactional
    public int encryptLegacyPersonPii() {
        int converted = 0;
        for (Map.Entry<String, String> column : PERSON_COLUMNS.entrySet()) {
            converted += encryptColumn(column.getKey(), column.getValue());
        }
        if (converted > 0) {
            log.info("PII backfill encrypted {} legacy person column value(s)", converted);
        } else {
            log.info("PII backfill found no legacy plaintext person PII to convert");
        }
        return converted;
    }

    private int encryptColumn(String column, String context) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, " + column + " AS value FROM persons WHERE " + column + " IS NOT NULL");
        int converted = 0;
        for (Map<String, Object> row : rows) {
            Object raw = row.get("value");
            if (!(raw instanceof String value)) {
                continue;
            }
            if (!cipher.isEncrypted(value)) {
                jdbc.update(
                        "UPDATE persons SET " + column + " = ? WHERE id = ?",
                        cipher.encrypt(value, context),
                        row.get("id"));
                converted++;
            }
        }
        return converted;
    }
}
