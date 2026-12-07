package io.sag.catalog;

import io.sag.model.AuthenticationMethod;
import io.sag.model.Classification;
import io.sag.model.ComponentType;
import io.sag.model.Criticality;
import io.sag.model.DataCategory;
import io.sag.model.DataRole;
import io.sag.model.EncryptionLevel;
import io.sag.model.FlowScope;
import io.sag.model.HostingModel;
import io.sag.model.InteractionStyle;
import io.sag.model.Labelled;
import io.sag.model.Lifecycle;
import io.sag.model.TrustLevel;
import io.sag.model.ZoneKind;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Vocabulaire du modèle (valeurs autorisées, libellés, descriptions) : source de vérité pour l'UI, les agents et les exports. */
public final class Catalog {
    public static final List<String> PROTOCOL_SUGGESTIONS = List.of("HTTPS/REST", "HTTP", "gRPC", "GraphQL", "SOAP",
            "WebSocket", "Kafka", "AMQP", "MQTT", "JMS", "IBM MQ", "SQS", "JDBC/SQL", "ODBC", "CDC", "SFTP", "FTP",
            "SMB/CIFS", "NFS", "S3 API", "SMTP", "LDAP", "Syslog", "OTLP", "EDI", "MLLP/HL7", "Fichier plat", "Autre");

    private Catalog() {}

    public record Entry(String value, String label, String description, String category) {}

    public static Map<String, Object> build() {
        Map<String, Object> catalog = new LinkedHashMap<>();
        catalog.put("componentTypes", Arrays.stream(ComponentType.values())
                .map(t -> new Entry(t.name(), t.label(), t.description(), t.category()))
                .toList());
        catalog.put("componentCategories", List.of(
                new Entry("actor", "Acteurs", "Personnes et organisations externes.", null),
                new Entry("application", "Applications", "Applications, services et systèmes.", null),
                new Entry("messaging", "Messagerie", "Brokers, files et bus d'événements.", null),
                new Entry("data", "Données", "Bases de données et stockages.", null),
                new Entry("infrastructure", "Infrastructure & sécurité", "Réseau, identité, secrets, supervision.",
                        null),
                new Entry("analytics", "Analytique", "Restitution et IA.", null),
                new Entry("other", "Autres", "Divers.", null)));
        catalog.put("zoneKinds", entries(ZoneKind.values()));
        catalog.put("trustLevels", entries(TrustLevel.values()));
        catalog.put("criticalities", entries(Criticality.values()));
        catalog.put("lifecycles", entries(Lifecycle.values()));
        catalog.put("hostingModels", entries(HostingModel.values()));
        catalog.put("interactionStyles", entries(InteractionStyle.values()));
        catalog.put("flowScopes", entries(FlowScope.values()));
        catalog.put("encryptionLevels", entries(EncryptionLevel.values()));
        catalog.put("authenticationMethods", entries(AuthenticationMethod.values()));
        catalog.put("classifications", entries(Classification.values()));
        catalog.put("dataCategories", entries(DataCategory.values()));
        catalog.put("dataRoles", entries(DataRole.values()));
        catalog.put("protocolSuggestions", PROTOCOL_SUGGESTIONS);
        catalog.put("cloudProviderSuggestions", List.of("AWS", "Azure", "GCP", "OVHcloud", "Scaleway", "Oracle Cloud",
                "IBM Cloud", "Alibaba Cloud", "On-premise"));
        return catalog;
    }

    private static List<Entry> entries(Labelled[] values) {
        return Arrays.stream(values).map(v -> new Entry(v.name(), v.label(), v.description(), null)).toList();
    }

    public static String label(Labelled value) {
        return value == null ? "" : value.label();
    }
}
