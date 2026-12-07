package io.sag.model;

/** Nature d'une zone (frontière de confiance, hébergement ou regroupement logique). */
public enum ZoneKind implements Labelled {
    INTERNET("Internet", "Réseau public, non maîtrisé."),
    PARTNER_NETWORK("Réseau partenaire", "SI d'un partenaire ou d'un tiers."),
    CLOUD_PROVIDER("Fournisseur cloud", "Compte ou organisation chez un fournisseur cloud (AWS, Azure, GCP, OVH...)."),
    CLOUD_REGION("Région cloud", "Région ou zone de disponibilité cloud."),
    VPC("VPC / VNet", "Réseau privé virtuel cloud."),
    SUBNET("Sous-réseau", "Sous-réseau (public, privé, données)."),
    DMZ("DMZ", "Zone démilitarisée exposée à Internet."),
    ON_PREMISE("On-premise", "Infrastructure hébergée en propre."),
    DATACENTER("Datacenter", "Centre de données physique."),
    K8S_CLUSTER("Cluster Kubernetes", "Cluster ou namespace Kubernetes / OpenShift."),
    SAAS_TENANT("Tenant SaaS", "Espace hébergé chez un éditeur SaaS."),
    BUSINESS_DOMAIN("Domaine métier", "Regroupement fonctionnel (bounded context, domaine)."),
    TEAM("Équipe", "Périmètre d'une équipe."),
    OTHER("Autre", "Autre regroupement.");

    private final String label;
    private final String description;

    ZoneKind(String label, String description) {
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
