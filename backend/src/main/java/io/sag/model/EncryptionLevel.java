package io.sag.model;

/** Protection en transit d'un flux. */
public enum EncryptionLevel implements Labelled {
    NONE("Aucun", "Flux en clair."),
    TLS("TLS", "Chiffrement TLS (HTTPS, SSL)."),
    MTLS("mTLS", "TLS mutuel avec authentification client par certificat."),
    VPN("VPN / tunnel", "Transport dans un tunnel chiffré (IPsec, VPN)."),
    APPLICATION_LEVEL("Chiffrement applicatif", "Charge utile chiffrée de bout en bout (PGP, JWE)."),
    UNKNOWN("Inconnu", "Non renseigné ou non vérifié.");

    private final String label;
    private final String description;

    EncryptionLevel(String label, String description) {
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
