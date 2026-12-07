package io.sag.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Modèle d'architecture complet : document racine persisté et échangé. */
public record ArchitectureModel(
        String id,
        String name,
        String description,
        String version,
        long revision,
        Instant createdAt,
        Instant updatedAt,
        ModelContext context,
        List<String> tags,
        Map<String, String> properties,
        List<Zone> zones,
        List<Component> components,
        List<Flow> flows,
        List<DataObject> dataObjects,
        List<Scenario> scenarios) {
    public ArchitectureModel {
        context = context == null ? ModelContext.empty() : context;
        tags = Defaults.list(tags);
        properties = Defaults.map(properties);
        zones = Defaults.list(zones);
        components = Defaults.list(components);
        flows = Defaults.list(flows);
        dataObjects = Defaults.list(dataObjects);
        scenarios = Defaults.list(scenarios);
    }

    public ArchitectureModel withIdentity(String newId, Instant created, Instant updated, long newRevision) {
        return new ArchitectureModel(newId, name, description, version, newRevision, created, updated, context, tags,
                properties, zones, components, flows, dataObjects, scenarios);
    }

    public ArchitectureModel withName(String newName) {
        return new ArchitectureModel(id, newName, description, version, revision, createdAt, updatedAt, context, tags,
                properties, zones, components, flows, dataObjects, scenarios);
    }

    public ArchitectureModel withElements(
            List<Zone> newZones,
            List<Component> newComponents,
            List<Flow> newFlows,
            List<DataObject> newDataObjects,
            List<Scenario> newScenarios) {
        return new ArchitectureModel(id, name, description, version, revision, createdAt, updatedAt, context, tags,
                properties, newZones, newComponents, newFlows, newDataObjects, newScenarios);
    }
}
