package io.sag.model;

/** Nature d'un composant de l'architecture, regroupée par catégorie pour la palette et la documentation. */
public enum ComponentType implements Labelled {
    // Acteurs
    USER("actor", "Utilisateur", "Personne humaine interagissant avec le système (client, agent, administrateur)."),
    EXTERNAL_ACTOR("actor", "Acteur externe", "Organisation ou partenaire externe (banque, transporteur, autorité)."),
    // Applications
    WEB_APP("application", "Application web", "Front-end web (SPA, site, portail)."),
    MOBILE_APP("application", "Application mobile", "Application mobile native ou hybride."),
    API_GATEWAY("application", "API Gateway", "Point d'entrée des API : routage, authentification, quotas."),
    MICROSERVICE("application", "Microservice", "Service autonome déployé indépendamment, avec son propre périmètre."),
    BACKEND_SERVICE("application", "Service back-end", "Application serveur (monolithe, BFF, service métier)."),
    SERVERLESS_FUNCTION("application", "Fonction serverless", "Fonction à la demande (Lambda, Azure Function, Cloud Run job)."),
    BATCH_JOB("application", "Traitement batch", "Traitement planifié ou déclenché sur des lots de données."),
    ETL("application", "ETL / ELT", "Chaîne d'extraction, transformation et chargement de données."),
    LEGACY_APP("application", "Application legacy", "Application historique (souvent peu évolutive, technologie ancienne)."),
    MAINFRAME("application", "Mainframe", "Système central (z/OS, AS/400, COBOL, CICS)."),
    SAAS("application", "SaaS", "Service logiciel hébergé par un éditeur tiers (CRM, ERP, paie...)."),
    EXTERNAL_SYSTEM("application", "Système externe", "Système d'information tiers hors du périmètre maîtrisé."),
    // Messagerie
    MESSAGE_BROKER("messaging", "Message broker", "Courtier de messages (Kafka, RabbitMQ, ActiveMQ, Pulsar)."),
    QUEUE("messaging", "File de messages", "File point à point (SQS, queue JMS/AMQP)."),
    TOPIC("messaging", "Topic / flux", "Topic publish/subscribe ou flux d'événements."),
    EVENT_BUS("messaging", "Bus d'événements", "Bus d'événements managé (EventBridge, Event Grid, Pub/Sub)."),
    ESB("messaging", "ESB / middleware", "Bus de services d'entreprise ou middleware d'intégration."),
    // Données
    RELATIONAL_DB("data", "Base relationnelle", "SGBD relationnel (PostgreSQL, Oracle, SQL Server, MySQL)."),
    DOCUMENT_DB("data", "Base documentaire", "Base NoSQL orientée documents (MongoDB, Cosmos DB, Firestore)."),
    KEY_VALUE_DB("data", "Base clé/valeur", "Base clé/valeur ou large colonne (DynamoDB, Cassandra)."),
    CACHE("data", "Cache", "Cache en mémoire (Redis, Memcached)."),
    GRAPH_DB("data", "Base graphe", "Base orientée graphe (Neo4j, Neptune)."),
    TIME_SERIES_DB("data", "Base séries temporelles", "Base de séries temporelles (InfluxDB, Timescale)."),
    SEARCH_ENGINE("data", "Moteur de recherche", "Index de recherche (Elasticsearch, OpenSearch, Solr)."),
    DATA_WAREHOUSE("data", "Entrepôt de données", "Data warehouse analytique (Snowflake, BigQuery, Redshift)."),
    DATA_LAKE("data", "Data lake", "Lac de données (S3/ADLS + formats ouverts, lakehouse)."),
    OBJECT_STORAGE("data", "Stockage objet", "Stockage objet (S3, Blob Storage, GCS, MinIO)."),
    FILE_SHARE("data", "Partage de fichiers", "Partage de fichiers, NAS, serveur SFTP."),
    // Infrastructure et sécurité
    LOAD_BALANCER("infrastructure", "Load balancer", "Répartiteur de charge / reverse proxy."),
    CDN("infrastructure", "CDN", "Réseau de diffusion de contenu."),
    FIREWALL("infrastructure", "Pare-feu / WAF", "Filtrage réseau ou applicatif."),
    VPN_GATEWAY("infrastructure", "Passerelle VPN", "Interconnexion réseau chiffrée (VPN, Direct Connect, ExpressRoute)."),
    IDENTITY_PROVIDER("infrastructure", "Fournisseur d'identité", "IdP / IAM (Keycloak, Entra ID, Okta, Cognito)."),
    SECRETS_VAULT("infrastructure", "Coffre de secrets", "Gestion de secrets et de clés (Vault, KMS, Key Vault)."),
    MONITORING("infrastructure", "Supervision", "Observabilité : logs, métriques, traces, SIEM."),
    // Analytique
    BI_REPORTING("analytics", "BI / reporting", "Outil de restitution décisionnelle (Power BI, Tableau, Looker)."),
    ML_PLATFORM("analytics", "Plateforme ML / IA", "Entraînement et service de modèles (SageMaker, Vertex AI, MLflow)."),
    OTHER("other", "Autre", "Composant ne rentrant dans aucune autre catégorie.");

    private final String category;
    private final String label;
    private final String description;

    ComponentType(String category, String label, String description) {
        this.category = category;
        this.label = label;
        this.description = description;
    }

    public String category() {
        return category;
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    public String description() {
        return description;
    }

    /** Composant hors du périmètre maîtrisé par l'organisation. */
    public boolean isExternal() {
        return this == EXTERNAL_ACTOR || this == EXTERNAL_SYSTEM || this == SAAS;
    }

    public boolean isDataStore() {
        return "data".equals(category);
    }

    public boolean isMessaging() {
        return "messaging".equals(category);
    }
}
