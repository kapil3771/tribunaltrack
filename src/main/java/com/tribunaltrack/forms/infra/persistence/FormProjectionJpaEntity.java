package com.tribunaltrack.forms.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "form_projection_fields")
public class FormProjectionJpaEntity extends BaseEntity {
    @Column(name = "form_submission_id", nullable = false) private Long formSubmissionId;
    @Column(name = "field_path", nullable = false, length = 500) private String fieldPath;
    @Column(name = "value_type", nullable = false, length = 50) private String valueType;
    @Column(name = "value_text", columnDefinition = "text") private String valueText;

    public Long getFormSubmissionId() { return formSubmissionId; }
    public void setFormSubmissionId(Long value) { this.formSubmissionId = value; }
    public String getFieldPath() { return fieldPath; }
    public void setFieldPath(String value) { this.fieldPath = value; }
    public String getValueType() { return valueType; }
    public void setValueType(String value) { this.valueType = value; }
    public String getValueText() { return valueText; }
    public void setValueText(String value) { this.valueText = value; }
}
