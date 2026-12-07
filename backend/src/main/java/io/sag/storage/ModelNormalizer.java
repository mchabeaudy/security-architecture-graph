package io.sag.storage;

import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.DataObject;
import io.sag.model.DataUsage;
import io.sag.model.Flow;
import io.sag.model.Scenario;
import io.sag.model.Zone;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Tolérance pour les clients (humains ou agents) : une référence (zoneId, parentId, sourceId, targetId, dataObjectId,
 * flowId) peut être donnée par le nom de l'élément visé ; elle est convertie ici en identifiant.
 */
final class ModelNormalizer {
    private ModelNormalizer() {}

    static ArchitectureModel resolveReferences(ArchitectureModel model) {
        Function<String, String> zone = resolver(model.zones(), Zone::id, Zone::name);
        Function<String, String> component = resolver(model.components(), Component::id, Component::name);
        Function<String, String> data = resolver(model.dataObjects(), DataObject::id, DataObject::name);
        Function<String, String> flow = resolver(model.flows(), Flow::id, Flow::name);

        List<Zone> zones = model.zones().stream()
                .map(z -> new Zone(z.id(), z.name(), z.kind(), zone.apply(z.parentId()), z.provider(), z.trustLevel(),
                        z.description(), z.owner(), z.tags(), z.properties(), z.color(), z.layout()))
                .toList();
        List<Component> components = model.components().stream()
                .map(c -> new Component(c.id(), c.name(), c.type(), c.technology(), zone.apply(c.zoneId()),
                        c.description(), c.owner(), c.criticality(), c.lifecycle(), c.hosting(),
                        c.dataUsages().stream()
                                .map(u -> new DataUsage(data.apply(u.dataObjectId()), u.role(), u.description()))
                                .toList(),
                        c.tags(), c.properties(), c.layout()))
                .toList();
        List<Flow> flows = model.flows().stream()
                .map(f -> new Flow(f.id(), f.name(), component.apply(f.sourceId()), component.apply(f.targetId()),
                        f.description(), f.protocol(), f.interaction(), f.bidirectional(), f.scope(),
                        f.dataObjectIds().stream().map(data).toList(), f.encryption(), f.authentication(),
                        f.channel(), f.frequency(), f.volume(), f.lifecycle(), f.tags(), f.properties(), f.layout()))
                .toList();
        List<Scenario> scenarios = model.scenarios().stream()
                .map(s -> new Scenario(s.id(), s.name(), s.description(), s.steps().stream()
                        .map(st -> new Scenario.ScenarioStep(flow.apply(st.flowId()), st.description()))
                        .toList()))
                .toList();
        return model.withElements(zones, components, flows, model.dataObjects(), scenarios);
    }

    private static <T> Function<String, String> resolver(
            List<T> elements, Function<T, String> id, Function<T, String> name) {
        Map<String, String> ids = new HashMap<>();
        Map<String, String> byName = new HashMap<>();
        for (T element : elements) {
            if (id.apply(element) != null) {
                ids.put(id.apply(element), id.apply(element));
            }
            if (name.apply(element) != null && id.apply(element) != null) {
                byName.putIfAbsent(name.apply(element).trim().toLowerCase(Locale.ROOT), id.apply(element));
            }
        }
        return ref -> {
            if (ref == null || ref.isBlank()) {
                return null;
            }
            if (ids.containsKey(ref)) {
                return ref;
            }
            return byName.getOrDefault(ref.trim().toLowerCase(Locale.ROOT), ref);
        };
    }
}
