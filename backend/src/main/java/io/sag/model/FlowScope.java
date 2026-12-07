package io.sag.model;

/** Portée d'un flux par rapport au périmètre de l'organisation. */
public enum FlowScope implements Labelled {
    INTERNAL("Interne", "Flux entre composants maîtrisés."),
    EXTERNAL("Externe", "Flux avec un tiers, Internet ou un SaaS.");

    private final String label;
    private final String description;

    FlowScope(String label, String description) {
        this.label = label;
        this.description = description;
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    public String description() {
        return description;
    }
}
