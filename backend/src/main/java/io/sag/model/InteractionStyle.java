package io.sag.model;

/** Mode d'interaction d'un flux. */
public enum InteractionStyle implements Labelled {
    SYNC_REQUEST("Requête synchrone", "Appel requête/réponse (REST, gRPC, SOAP, SQL)."),
    ASYNC_MESSAGE("Message asynchrone", "Envoi de message point à point via une file."),
    ASYNC_EVENT("Événement asynchrone", "Publication/abonnement d'événements."),
    STREAMING("Streaming", "Flux continu de données (CDC, streaming temps réel)."),
    BATCH("Batch", "Transfert par lots planifié."),
    FILE_TRANSFER("Transfert de fichiers", "Dépôt/récupération de fichiers (SFTP, partage)."),
    REPLICATION("Réplication", "Réplication de données entre stockages."),
    USER_INTERACTION("Interaction utilisateur", "Interaction humaine avec une interface.");

    private final String label;
    private final String description;

    InteractionStyle(String label, String description) {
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
