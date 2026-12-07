package io.sag.model;

import java.util.List;
import java.util.Map;

/** Zone : frontière de confiance, hébergement (cloud, on-premise, réseau) ou regroupement logique. Imbriquable. */
public record Zone(
        String id,
        String name,
        ZoneKind kind,
        String parentId,
        String provider,
        TrustLevel trustLevel,
        String description,
        String owner,
        List<String> tags,
        Map<String, String> properties,
        String color,
        Bounds layout) {
    public Zone {
        tags = Defaults.list(tags);
        properties = Defaults.map(properties);
    }

    public Zone withLayout(Bounds newLayout) {
        return new Zone(id, name, kind, parentId, provider, trustLevel, description, owner, tags, properties, color,
                newLayout);
    }
}
