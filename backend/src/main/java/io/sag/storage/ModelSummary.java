package io.sag.storage;

import io.sag.model.ArchitectureModel;
import java.time.Instant;
import java.util.List;

/** Vue résumée d'un modèle pour les listes. */
public record ModelSummary(
        String id,
        String name,
        String description,
        String version,
        long revision,
        Instant updatedAt,
        List<String> tags,
        int zones,
        int components,
        int flows,
        int dataObjects,
        int scenarios) {
    public static ModelSummary of(ArchitectureModel m) {
        return new ModelSummary(m.id(), m.name(), m.description(), m.version(), m.revision(), m.updatedAt(), m.tags(),
                m.zones().size(), m.components().size(), m.flows().size(), m.dataObjects().size(),
                m.scenarios().size());
    }
}
