package com.ckdcare.common;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** Business-rule validation failure tied to specific form fields (rendered like bean-validation errors). */
public class FieldValidationException extends ApiException {

    private final Map<String, String> errors;

    public FieldValidationException(Map<String, String> errors) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields need attention");
        this.errors = Map.copyOf(errors);
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
