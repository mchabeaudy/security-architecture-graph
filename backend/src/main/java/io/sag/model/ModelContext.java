package io.sag.model;

import java.util.List;

/**
 * Contexte documentaire du modèle : ce qu'un rédacteur (humain ou outil) doit savoir pour expliquer l'architecture.
 */
public record ModelContext(
        String purpose,
        String scope,
        List<String> stakeholders,
        List<String> assumptions,
        List<String> constraints,
        List<String> glossary) {
    public ModelContext {
        stakeholders = Defaults.list(stakeholders);
        assumptions = Defaults.list(assumptions);
        constraints = Defaults.list(constraints);
        glossary = Defaults.list(glossary);
    }

    public static ModelContext empty() {
        return new ModelContext(null, null, null, null, null, null);
    }
}
