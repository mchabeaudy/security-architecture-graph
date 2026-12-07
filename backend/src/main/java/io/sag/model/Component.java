package io.sag.model;

import java.util.List;
import java.util.Map;

/** Composant de l'architecture : application, service, stockage, broker, acteur, équipement... */
public record Component(
        String id,
        String name,
        ComponentType type,
        String technology,
        String zoneId,
        String description,
        String owner,
        Criticality criticality,
        Lifecycle lifecycle,
        HostingModel hosting,
        List<DataUsage> dataUsages,
        List<String> tags,
        Map<String, String> properties,
        Bounds layout) {
    public Component {
        dataUsages = Defaults.list(dataUsages);
        tags = Defaults.list(tags);
        properties = Defaults.map(properties);
    }

    public Component withLayout(Bounds newLayout) {
        return new Component(id, name, type, technology, zoneId, description, owner, criticality, lifecycle, hosting,
                dataUsages, tags, properties, newLayout);
    }
}
