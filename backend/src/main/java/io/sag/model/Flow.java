package io.sag.model;

import java.util.List;
import java.util.Map;

/**
 * Flux de données orienté de {@code sourceId} vers {@code targetId} (sens du déplacement de la donnée, ou de l'appel
 * pour une requête synchrone). Un flux via un broker se modélise en deux flux : producteur → broker → consommateur.
 */
public record Flow(
        String id,
        String name,
        String sourceId,
        String targetId,
        String description,
        String protocol,
        InteractionStyle interaction,
        boolean bidirectional,
        FlowScope scope,
        List<String> dataObjectIds,
        EncryptionLevel encryption,
        AuthenticationMethod authentication,
        String channel,
        String frequency,
        String volume,
        Lifecycle lifecycle,
        List<String> tags,
        Map<String, String> properties,
        EdgeLayout layout) {
    public Flow {
        dataObjectIds = Defaults.list(dataObjectIds);
        tags = Defaults.list(tags);
        properties = Defaults.map(properties);
    }
}
