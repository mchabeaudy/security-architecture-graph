package io.sag.model;

/** Modèle d'hébergement d'un composant. */
public enum HostingModel implements Labelled {
    ON_PREMISE("On-premise", "Serveurs physiques ou virtuels internes."),
    IAAS("IaaS", "Machines virtuelles cloud."),
    CAAS("Conteneurs", "Conteneurs orchestrés (Kubernetes, ECS)."),
    PAAS("PaaS / managé", "Service managé par le fournisseur cloud."),
    FAAS("Serverless", "Fonctions à la demande."),
    SAAS("SaaS", "Logiciel hébergé par un éditeur."),
    EXTERNAL("Externe", "Hors du périmètre maîtrisé."),
    CLIENT_DEVICE("Poste / terminal", "Exécuté sur le terminal de l'utilisateur.");

    private final String label;
    private final String description;

    HostingModel(String label, String description) {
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
