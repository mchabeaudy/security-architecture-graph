package io.sag.model;

/** Rôle d'un composant vis-à-vis d'un objet de données. */
public enum DataRole implements Labelled {
    SOURCE_OF_TRUTH("Source de vérité", "Référentiel maître de la donnée."),
    STORES_COPY("Stocke une copie", "Réplique, cache ou copie dérivée."),
    PRODUCES("Produit", "Crée ou émet la donnée sans en être le référentiel."),
    PROCESSES("Traite", "Transforme ou enrichit la donnée en transit."),
    CONSUMES("Consomme", "Lit ou reçoit la donnée."),
    ARCHIVES("Archive", "Conservation longue durée.");

    private final String label;
    private final String description;

    DataRole(String label, String description) {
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
