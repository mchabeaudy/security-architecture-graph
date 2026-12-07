package io.sag.model;

/** Catégorie fonctionnelle ou réglementaire d'une donnée. */
public enum DataCategory implements Labelled {
    PERSONAL("Donnée personnelle", "Donnée à caractère personnel (RGPD)."),
    SENSITIVE_PERSONAL("Donnée personnelle sensible", "Santé, opinions, biométrie... (RGPD art. 9)."),
    FINANCIAL("Donnée financière", "Paiement, facturation, comptabilité (PCI-DSS le cas échéant)."),
    HEALTH("Donnée de santé", "Donnée de santé (HDS)."),
    CREDENTIALS("Secret / authentifiant", "Mots de passe, jetons, clés, certificats."),
    BUSINESS("Donnée métier", "Donnée métier non personnelle (commandes, produits, stocks)."),
    TECHNICAL("Donnée technique", "Logs, métriques, configuration."),
    REFERENCE("Référentiel", "Données de référence partagées."),
    ANALYTICS("Donnée analytique", "Agrégats, indicateurs, données dérivées.");

    private final String label;
    private final String description;

    DataCategory(String label, String description) {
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
