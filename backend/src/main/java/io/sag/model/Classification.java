package io.sag.model;

/** Niveau de classification d'une donnée. */
public enum Classification implements Labelled {
    PUBLIC("Public", "Diffusable sans restriction."),
    INTERNAL("Interne", "Réservé à l'organisation."),
    CONFIDENTIAL("Confidentiel", "Accès restreint, impact fort en cas de fuite."),
    SECRET("Secret", "Accès très restreint (secrets, clés, données hautement sensibles).");

    private final String label;
    private final String description;

    Classification(String label, String description) {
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
