package io.sag.model;

/** Mécanisme d'authentification utilisé sur un flux. */
public enum AuthenticationMethod implements Labelled {
    NONE("Aucune", "Pas d'authentification."),
    API_KEY("Clé d'API", "Clé ou jeton statique."),
    BASIC("Basic / login", "Identifiant et mot de passe."),
    OAUTH2("OAuth 2", "Jeton OAuth 2 (client credentials, authorization code)."),
    OIDC("OpenID Connect", "Authentification fédérée OIDC."),
    SAML("SAML", "Fédération SAML."),
    MTLS("Certificat client", "Authentification par certificat (mTLS)."),
    KERBEROS("Kerberos", "Authentification Kerberos / AD."),
    SERVICE_ACCOUNT("Compte de service / IAM", "Rôle IAM, identité managée, compte technique."),
    UNKNOWN("Inconnue", "Non renseignée ou non vérifiée.");

    private final String label;
    private final String description;

    AuthenticationMethod(String label, String description) {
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
