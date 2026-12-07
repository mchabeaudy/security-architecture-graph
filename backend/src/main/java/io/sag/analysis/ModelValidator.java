package io.sag.analysis;

import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.DataObject;
import io.sag.model.DataUsage;
import io.sag.model.Flow;
import io.sag.model.Scenario;
import io.sag.model.Zone;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Contrôle l'intégrité référentielle d'un modèle. Un modèle invalide n'est jamais persisté. */
public final class ModelValidator {
    public static final Pattern ID_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.:-]{0,99}$");

    private ModelValidator() {}

    public static List<ValidationIssue> validate(ArchitectureModel model) {
        List<ValidationIssue> issues = new ArrayList<>();
        if (blank(model.name())) {
            issues.add(new ValidationIssue(model.id(), "name", "Le modèle doit avoir un nom."));
        }
        Set<String> allIds = new HashSet<>();
        checkIds(model.zones(), Zone::id, Zone::name, "zone", allIds, issues);
        checkIds(model.components(), Component::id, Component::name, "component", allIds, issues);
        checkIds(model.flows(), Flow::id, f -> f.id(), "flow", allIds, issues);
        checkIds(model.dataObjects(), DataObject::id, DataObject::name, "dataObject", allIds, issues);
        checkIds(model.scenarios(), Scenario::id, Scenario::name, "scenario", allIds, issues);

        Set<String> zoneIds = ids(model.zones(), Zone::id);
        Set<String> componentIds = ids(model.components(), Component::id);
        Set<String> flowIds = ids(model.flows(), Flow::id);
        Set<String> dataIds = ids(model.dataObjects(), DataObject::id);

        Map<String, String> parents = new HashMap<>();
        for (Zone zone : model.zones()) {
            if (zone.parentId() != null) {
                if (!zoneIds.contains(zone.parentId())) {
                    issues.add(new ValidationIssue(zone.id(), "parentId", "Zone parente inconnue : " + zone.parentId()));
                } else {
                    parents.put(zone.id(), zone.parentId());
                }
            }
        }
        for (Zone zone : model.zones()) {
            Set<String> seen = new HashSet<>();
            String current = zone.id();
            while (current != null) {
                if (!seen.add(current)) {
                    issues.add(new ValidationIssue(zone.id(), "parentId", "Cycle dans la hiérarchie des zones."));
                    break;
                }
                current = parents.get(current);
            }
        }
        for (Component component : model.components()) {
            if (component.type() == null) {
                issues.add(new ValidationIssue(component.id(), "type", "Type de composant obligatoire."));
            }
            if (component.zoneId() != null && !zoneIds.contains(component.zoneId())) {
                issues.add(new ValidationIssue(component.id(), "zoneId", "Zone inconnue : " + component.zoneId()));
            }
            for (DataUsage usage : component.dataUsages()) {
                if (!dataIds.contains(usage.dataObjectId())) {
                    issues.add(new ValidationIssue(component.id(), "dataUsages",
                            "Objet de données inconnu : " + usage.dataObjectId()));
                }
                if (usage.role() == null) {
                    issues.add(new ValidationIssue(component.id(), "dataUsages", "Rôle obligatoire pour "
                            + usage.dataObjectId()));
                }
            }
        }
        for (Flow flow : model.flows()) {
            if (!componentIds.contains(flow.sourceId())) {
                issues.add(new ValidationIssue(flow.id(), "sourceId", "Composant source inconnu : " + flow.sourceId()));
            }
            if (!componentIds.contains(flow.targetId())) {
                issues.add(new ValidationIssue(flow.id(), "targetId", "Composant cible inconnu : " + flow.targetId()));
            }
            for (String dataId : flow.dataObjectIds()) {
                if (!dataIds.contains(dataId)) {
                    issues.add(new ValidationIssue(flow.id(), "dataObjectIds", "Objet de données inconnu : " + dataId));
                }
            }
        }
        for (Scenario scenario : model.scenarios()) {
            for (Scenario.ScenarioStep step : scenario.steps()) {
                if (!flowIds.contains(step.flowId())) {
                    issues.add(new ValidationIssue(scenario.id(), "steps", "Flux inconnu : " + step.flowId()));
                }
            }
        }
        return issues;
    }

    private static <T> void checkIds(
            List<T> elements,
            Function<T, String> id,
            Function<T, String> name,
            String kind,
            Set<String> allIds,
            List<ValidationIssue> issues) {
        for (T element : elements) {
            String value = id.apply(element);
            if (blank(value) || !ID_PATTERN.matcher(value).matches()) {
                issues.add(new ValidationIssue(value, "id", "Identifiant de " + kind + " absent ou invalide (attendu : "
                        + ID_PATTERN.pattern() + ")."));
            } else if (!allIds.add(value)) {
                issues.add(new ValidationIssue(value, "id", "Identifiant dupliqué : " + value));
            }
            if (!"flow".equals(kind) && blank(name.apply(element))) {
                issues.add(new ValidationIssue(value, "name", "Nom obligatoire (" + kind + ")."));
            }
        }
    }

    private static <T> Set<String> ids(List<T> elements, Function<T, String> id) {
        return elements.stream().map(id).collect(Collectors.toSet());
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
