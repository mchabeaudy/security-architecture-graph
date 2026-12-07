package io.sag.model;

/** Criticité métier d'un composant. */
public enum Criticality implements Labelled {
    LOW("Faible", "Indisponibilité tolérable."),
    MEDIUM("Moyenne", "Impact modéré."),
    HIGH("Haute", "Impact fort sur l'activité."),
    CRITICAL("Critique", "Indispensable, impact majeur ou réglementaire.");

    private final String label;
    private final String description;

    Criticality(String label, String description) {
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
