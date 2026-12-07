package io.sag.api;

import io.sag.analysis.ValidationIssue;
import java.util.List;

/** Requête refusée ; {@code issues} détaille les incohérences du modèle résultant le cas échéant. */
public class BadRequestException extends RuntimeException {
    private final List<ValidationIssue> issues;

    public BadRequestException(String message) {
        this(message, List.of());
    }

    public BadRequestException(String message, List<ValidationIssue> issues) {
        super(message);
        this.issues = List.copyOf(issues);
    }

    public List<ValidationIssue> issues() {
        return issues;
    }
}
