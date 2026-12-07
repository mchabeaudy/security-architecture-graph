package io.sag.model;

/** Niveau de confiance d'une zone, du moins au plus maîtrisé. */
public enum TrustLevel implements Labelled {
    UNTRUSTED("Non fiable", "Aucune confiance (Internet, utilisateurs anonymes)."),
    PARTNER("Partenaire", "Tiers identifié, sous contrat, mais non maîtrisé."),
    SEMI_TRUSTED("Semi-fiable", "Zone exposée mais contrôlée (DMZ)."),
    TRUSTED("Fiable", "Zone interne maîtrisée."),
    RESTRICTED("Restreinte", "Zone à accès restreint (données sensibles, coeur de SI).");

    private final String label;
    private final String description;

    TrustLevel(String label, String description) {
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
