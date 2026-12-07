package io.sag.model;

/** Statut de cycle de vie d'un composant ou d'un flux. */
public enum Lifecycle implements Labelled {
    PLANNED("Prévu", "Cible, pas encore construit."),
    IN_DEVELOPMENT("En construction", "En cours de réalisation."),
    ACTIVE("Actif", "En production."),
    LEGACY("Legacy", "En production, technologie ou conception historique."),
    DEPRECATED("Déprécié", "En cours de décommissionnement."),
    RETIRED("Retiré", "Décommissionné (conservé pour l'historique).");

    private final String label;
    private final String description;

    Lifecycle(String label, String description) {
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
