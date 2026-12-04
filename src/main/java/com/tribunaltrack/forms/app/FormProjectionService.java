package com.tribunaltrack.forms.app;

import com.tribunaltrack.forms.domain.model.FormFieldProjection;
import com.tribunaltrack.forms.domain.repository.FormProjectionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Projects nested form payloads into searchable field paths while retaining raw JSON. */
@Service
public class FormProjectionService {
    private final FormProjectionRepository repository;

    public FormProjectionService(FormProjectionRepository repository) {
        this.repository = repository;
    }

    public void project(Long submissionId, Map<String, Object> payload) {
        List<FormFieldProjection> fields = new ArrayList<>();
        flatten("", payload, fields);
        repository.replaceForSubmission(submissionId, fields);
    }

    public List<FormFieldProjection> fields(Long submissionId) {
        return repository.findBySubmissionId(submissionId);
    }

    private void flatten(String path, Object value, List<FormFieldProjection> fields) {
        if (value instanceof Map<?, ?> map) {
            map.forEach((key, nested) -> flatten(join(path, String.valueOf(key)), nested, fields));
        } else if (value instanceof List<?> list) {
            for (int index = 0; index < list.size(); index++) {
                flatten(path + "[" + index + "]", list.get(index), fields);
            }
        } else {
            String type = value == null ? "NULL" : value.getClass().getSimpleName().toUpperCase();
            fields.add(new FormFieldProjection(path, type, value == null ? null : String.valueOf(value)));
        }
    }

    private String join(String prefix, String key) {
        return prefix.isEmpty() ? key : prefix + "." + key;
    }
}
