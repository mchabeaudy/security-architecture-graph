package io.sag.export;

import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.DataObject;
import io.sag.model.Flow;
import io.sag.model.Zone;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Accès indexé aux éléments d'un modèle pour les exporteurs. */
final class ModelIndex {
    final ArchitectureModel model;
    final Map<String, Zone> zones = new LinkedHashMap<>();
    final Map<String, Component> components = new LinkedHashMap<>();
    final Map<String, Flow> flows = new LinkedHashMap<>();
    final Map<String, DataObject> data = new LinkedHashMap<>();

    ModelIndex(ArchitectureModel model) {
        this.model = model;
        model.zones().forEach(z -> zones.put(z.id(), z));
        model.components().forEach(c -> components.put(c.id(), c));
        model.flows().forEach(f -> flows.put(f.id(), f));
        model.dataObjects().forEach(d -> data.put(d.id(), d));
    }

    List<Zone> childZones(String parentId) {
        return model.zones().stream().filter(z -> Objects.equals(z.parentId(), parentId)).toList();
    }

    List<Component> componentsIn(String zoneId) {
        return model.components().stream().filter(c -> Objects.equals(c.zoneId(), zoneId)).toList();
    }

    String componentName(String id) {
        Component c = components.get(id);
        return c == null ? id : c.name();
    }

    String zoneName(String id) {
        Zone z = zones.get(id);
        return z == null ? "" : z.name();
    }

    String dataNames(List<String> ids) {
        return String.join(", ", ids.stream().map(id -> data.containsKey(id) ? data.get(id).name() : id).toList());
    }

    /** Libellé court d'un flux pour les diagrammes. */
    String flowLabel(Flow flow) {
        StringBuilder label = new StringBuilder();
        if (flow.name() != null && !flow.name().isBlank()) {
            label.append(flow.name());
        }
        if (flow.protocol() != null && !flow.protocol().isBlank()) {
            label.append(label.isEmpty() ? "" : " ").append("[").append(flow.protocol()).append("]");
        }
        return label.toString();
    }

    static String safeId(String id) {
        return "n_" + id.replaceAll("[^A-Za-z0-9_]", "_");
    }
}
