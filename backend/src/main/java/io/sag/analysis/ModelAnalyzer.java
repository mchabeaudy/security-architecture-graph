package io.sag.analysis;

import io.sag.model.ArchitectureModel;
import io.sag.model.AuthenticationMethod;
import io.sag.model.Classification;
import io.sag.model.Component;
import io.sag.model.DataObject;
import io.sag.model.DataRole;
import io.sag.model.DataUsage;
import io.sag.model.EncryptionLevel;
import io.sag.model.Flow;
import io.sag.model.FlowScope;
import io.sag.model.Lifecycle;
import io.sag.model.TrustLevel;
import io.sag.model.Zone;
import io.sag.model.ZoneKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Analyse dérivée d'un modèle : propriétés calculées des flux (portée, franchissement de frontière de confiance,
 * sensibilité), traçabilité des données (lignage), statistiques et constats de sécurité / qualité de modélisation.
 * Ces informations sont faites pour être reprises telles quelles par un outil de rédaction.
 */
public final class ModelAnalyzer {
    private static final Set<ZoneKind> EXTERNAL_ZONES =
            EnumSet.of(ZoneKind.INTERNET, ZoneKind.PARTNER_NETWORK, ZoneKind.SAAS_TENANT);
    private static final Set<TrustLevel> EXTERNAL_TRUST = EnumSet.of(TrustLevel.UNTRUSTED, TrustLevel.PARTNER);

    private final ArchitectureModel model;
    private final Map<String, Zone> zones;
    private final Map<String, Component> components;
    private final Map<String, DataObject> dataObjects;

    private ModelAnalyzer(ArchitectureModel model) {
        this.model = model;
        this.zones = index(model.zones(), Zone::id);
        this.components = index(model.components(), Component::id);
        this.dataObjects = index(model.dataObjects(), DataObject::id);
    }

    public static ModelAnalysis analyze(ArchitectureModel model) {
        return new ModelAnalyzer(model).run();
    }

    private ModelAnalysis run() {
        List<ModelAnalysis.FlowInsight> flowInsights = model.flows().stream().map(this::flowInsight).toList();
        Map<String, ModelAnalysis.FlowInsight> byFlow = index(flowInsights, ModelAnalysis.FlowInsight::flowId);
        List<ModelAnalysis.ComponentInsight> componentInsights =
                model.components().stream().map(this::componentInsight).toList();
        List<ModelAnalysis.DataLineage> lineage =
                model.dataObjects().stream().map(d -> lineage(d, byFlow)).toList();
        List<ModelAnalysis.Finding> findings = findings(byFlow, lineage);
        return new ModelAnalysis(
                statistics(flowInsights, findings),
                ModelValidator.validate(model),
                findings,
                flowInsights,
                componentInsights,
                lineage,
                zoneTree(null));
    }

    // ---------------------------------------------------------------- zones

    /** Chemin de zones (de la racine vers la zone la plus interne) d'un composant. */
    List<String> zonePath(String zoneId) {
        List<String> path = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        String current = zoneId;
        while (current != null && zones.containsKey(current) && seen.add(current)) {
            path.add(current);
            current = zones.get(current).parentId();
        }
        Collections.reverse(path);
        return path;
    }

    /** Niveau de confiance effectif : celui de la zone la plus interne qui en déclare un. */
    TrustLevel effectiveTrust(Component component) {
        List<String> path = zonePath(component.zoneId());
        for (int i = path.size() - 1; i >= 0; i--) {
            TrustLevel level = zones.get(path.get(i)).trustLevel();
            if (level != null) {
                return level;
            }
        }
        return null;
    }

    boolean isExternal(Component component) {
        if (component.type() != null && component.type().isExternal()) {
            return true;
        }
        if (component.hosting() == io.sag.model.HostingModel.EXTERNAL) {
            return true;
        }
        for (String zoneId : zonePath(component.zoneId())) {
            Zone zone = zones.get(zoneId);
            if (EXTERNAL_ZONES.contains(zone.kind())) {
                return true;
            }
        }
        TrustLevel trust = effectiveTrust(component);
        return trust != null && EXTERNAL_TRUST.contains(trust);
    }

    private List<ModelAnalysis.ZoneNode> zoneTree(String parentId) {
        return model.zones().stream()
                .filter(z -> Objects.equals(z.parentId(), parentId))
                .map(z -> new ModelAnalysis.ZoneNode(
                        z.id(),
                        z.name(),
                        z.kind(),
                        z.trustLevel(),
                        model.components().stream()
                                .filter(c -> z.id().equals(c.zoneId()))
                                .map(Component::id)
                                .toList(),
                        zoneTree(z.id())))
                .toList();
    }

    // ---------------------------------------------------------------- flux

    private ModelAnalysis.FlowInsight flowInsight(Flow flow) {
        Component source = components.get(flow.sourceId());
        Component target = components.get(flow.targetId());
        if (source == null || target == null) {
            return new ModelAnalysis.FlowInsight(flow.id(), flow.scope(), flow.scope() != null, false, null, null,
                    List.of(), List.of(), null, List.of(), List.of());
        }
        TrustLevel sourceTrust = effectiveTrust(source);
        TrustLevel targetTrust = effectiveTrust(target);
        boolean externalEnd = isExternal(source) || isExternal(target);
        FlowScope computed = externalEnd ? FlowScope.EXTERNAL : FlowScope.INTERNAL;
        List<String> sourcePath = zonePath(source.zoneId());
        List<String> targetPath = zonePath(target.zoneId());
        boolean crossesTrust = !Objects.equals(sourceTrust, targetTrust) || isExternal(source) != isExternal(target);
        List<String> crossedZones = crossedZones(sourcePath, targetPath);
        Classification max = flow.dataObjectIds().stream()
                .map(dataObjects::get)
                .filter(Objects::nonNull)
                .map(DataObject::classification)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);
        List<String> categories = flow.dataObjectIds().stream()
                .map(dataObjects::get)
                .filter(d -> d != null && d.category() != null)
                .map(d -> d.category().name())
                .distinct()
                .toList();
        return new ModelAnalysis.FlowInsight(
                flow.id(),
                flow.scope() != null ? flow.scope() : computed,
                flow.scope() != null,
                crossesTrust,
                sourceTrust,
                targetTrust,
                sourcePath,
                targetPath,
                max,
                categories,
                crossedZones);
    }

    /** Zones quittées puis entrées par le flux (hors ancêtres communs). */
    private static List<String> crossedZones(List<String> sourcePath, List<String> targetPath) {
        int common = 0;
        while (common < sourcePath.size() && common < targetPath.size()
                && sourcePath.get(common).equals(targetPath.get(common))) {
            common++;
        }
        List<String> crossed = new ArrayList<>();
        for (int i = sourcePath.size() - 1; i >= common; i--) {
            crossed.add(sourcePath.get(i));
        }
        crossed.addAll(targetPath.subList(common, targetPath.size()));
        return crossed;
    }

    // ---------------------------------------------------------------- composants

    private ModelAnalysis.ComponentInsight componentInsight(Component component) {
        List<String> inbound = model.flows().stream()
                .filter(f -> component.id().equals(f.targetId()))
                .map(Flow::id)
                .toList();
        List<String> outbound = model.flows().stream()
                .filter(f -> component.id().equals(f.sourceId()))
                .map(Flow::id)
                .toList();
        Set<String> data = new LinkedHashSet<>();
        component.dataUsages().forEach(u -> data.add(u.dataObjectId()));
        model.flows().stream()
                .filter(f -> component.id().equals(f.sourceId()) || component.id().equals(f.targetId()))
                .forEach(f -> data.addAll(f.dataObjectIds()));
        Classification max = data.stream()
                .map(dataObjects::get)
                .filter(d -> d != null && d.classification() != null)
                .map(DataObject::classification)
                .max(Comparator.naturalOrder())
                .orElse(null);
        return new ModelAnalysis.ComponentInsight(component.id(), zonePath(component.zoneId()),
                effectiveTrust(component), isExternal(component), inbound, outbound, List.copyOf(data), max);
    }

    // ---------------------------------------------------------------- données

    private ModelAnalysis.DataLineage lineage(DataObject data, Map<String, ModelAnalysis.FlowInsight> insights) {
        List<ModelAnalysis.DataHolder> holders = new ArrayList<>();
        for (Component component : model.components()) {
            for (DataUsage usage : component.dataUsages()) {
                if (data.id().equals(usage.dataObjectId())) {
                    holders.add(new ModelAnalysis.DataHolder(component.id(), usage.role(), usage.description()));
                }
            }
        }
        List<Flow> carrying = model.flows().stream()
                .filter(f -> f.dataObjectIds().contains(data.id()))
                .toList();
        Set<String> reached = new LinkedHashSet<>();
        holders.forEach(h -> reached.add(h.componentId()));
        carrying.forEach(f -> {
            reached.add(f.sourceId());
            reached.add(f.targetId());
        });
        Set<String> zonesTraversed = new LinkedHashSet<>();
        reached.stream()
                .map(components::get)
                .filter(Objects::nonNull)
                .forEach(c -> zonesTraversed.addAll(zonePath(c.zoneId())));
        boolean externallyExposed = reached.stream()
                .map(components::get)
                .anyMatch(c -> c != null && isExternal(c));
        List<String> sources = holders.stream()
                .filter(h -> h.role() == DataRole.SOURCE_OF_TRUTH)
                .map(ModelAnalysis.DataHolder::componentId)
                .toList();
        return new ModelAnalysis.DataLineage(
                data.id(),
                sources,
                holders,
                carrying.stream().map(Flow::id).toList(),
                List.copyOf(reached),
                List.copyOf(zonesTraversed),
                externallyExposed,
                carrying.stream().filter(f -> insights.get(f.id()).crossesTrustBoundary()).map(Flow::id).toList());
    }

    // ---------------------------------------------------------------- constats

    private List<ModelAnalysis.Finding> findings(
            Map<String, ModelAnalysis.FlowInsight> insights, List<ModelAnalysis.DataLineage> lineage) {
        List<ModelAnalysis.Finding> findings = new ArrayList<>();
        for (Flow flow : model.flows()) {
            ModelAnalysis.FlowInsight insight = insights.get(flow.id());
            String label = flowLabel(flow);
            boolean sensitive = insight.maxClassification() != null
                    && insight.maxClassification().compareTo(Classification.CONFIDENTIAL) >= 0;
            boolean unencrypted = flow.encryption() == null || flow.encryption() == EncryptionLevel.NONE
                    || flow.encryption() == EncryptionLevel.UNKNOWN;
            boolean noAuth = flow.authentication() == null || flow.authentication() == AuthenticationMethod.NONE
                    || flow.authentication() == AuthenticationMethod.UNKNOWN;
            if (sensitive && unencrypted) {
                findings.add(finding(ModelAnalysis.Severity.HIGH, "SENSITIVE_DATA_UNENCRYPTED",
                        "Le flux " + label + " transporte des données " + insight.maxClassification()
                                + " sans chiffrement en transit déclaré.",
                        flow.id()));
            }
            if (insight.scope() == FlowScope.EXTERNAL && noAuth
                    && flow.interaction() != io.sag.model.InteractionStyle.USER_INTERACTION) {
                findings.add(finding(ModelAnalysis.Severity.MEDIUM, "EXTERNAL_FLOW_WITHOUT_AUTHENTICATION",
                        "Le flux externe " + label + " n'a pas d'authentification déclarée.", flow.id()));
            }
            if (insight.crossesTrustBoundary() && unencrypted && !sensitive) {
                findings.add(finding(ModelAnalysis.Severity.MEDIUM, "TRUST_BOUNDARY_UNENCRYPTED",
                        "Le flux " + label + " franchit une frontière de confiance sans chiffrement déclaré.",
                        flow.id()));
            }
            if (insight.crossesTrustBoundary()) {
                findings.add(finding(ModelAnalysis.Severity.INFO, "TRUST_BOUNDARY_CROSSING",
                        "Le flux " + label + " franchit une frontière de confiance (" + insight.sourceTrust() + " → "
                                + insight.targetTrust() + ").",
                        flow.id()));
            }
            if (flow.dataObjectIds().isEmpty()) {
                findings.add(finding(ModelAnalysis.Severity.LOW, "FLOW_WITHOUT_DATA",
                        "Le flux " + label + " ne référence aucun objet de données.", flow.id()));
            }
            if (flow.protocol() == null || flow.protocol().isBlank()) {
                findings.add(finding(ModelAnalysis.Severity.LOW, "FLOW_WITHOUT_PROTOCOL",
                        "Le flux " + label + " n'a pas de protocole renseigné.", flow.id()));
            }
        }
        Set<String> connected = new LinkedHashSet<>();
        model.flows().forEach(f -> {
            connected.add(f.sourceId());
            connected.add(f.targetId());
        });
        for (Component component : model.components()) {
            if (!connected.contains(component.id())) {
                findings.add(finding(ModelAnalysis.Severity.LOW, "ISOLATED_COMPONENT",
                        "Le composant « " + component.name() + " » n'a aucun flux.", component.id()));
            }
            if ((component.owner() == null || component.owner().isBlank()) && !isExternal(component)
                    && component.type() != io.sag.model.ComponentType.USER) {
                findings.add(finding(ModelAnalysis.Severity.LOW, "COMPONENT_WITHOUT_OWNER",
                        "Le composant « " + component.name() + " » n'a pas de responsable.", component.id()));
            }
            boolean legacy = component.lifecycle() == Lifecycle.LEGACY || component.lifecycle() == Lifecycle.DEPRECATED;
            boolean handlesSensitive = component.dataUsages().stream()
                    .map(u -> dataObjects.get(u.dataObjectId()))
                    .anyMatch(d -> d != null && d.classification() != null
                            && d.classification().compareTo(Classification.CONFIDENTIAL) >= 0);
            if (legacy && handlesSensitive) {
                findings.add(finding(ModelAnalysis.Severity.MEDIUM, "LEGACY_WITH_SENSITIVE_DATA",
                        "Le composant " + component.lifecycle() + " « " + component.name()
                                + " » détient des données sensibles.",
                        component.id()));
            }
        }
        for (ModelAnalysis.DataLineage data : lineage) {
            DataObject object = dataObjects.get(data.dataObjectId());
            if (data.sourcesOfTruth().isEmpty()) {
                findings.add(finding(ModelAnalysis.Severity.MEDIUM, "DATA_WITHOUT_SOURCE_OF_TRUTH",
                        "La donnée « " + object.name() + " » n'a pas de source de vérité déclarée.", object.id()));
            } else if (data.sourcesOfTruth().size() > 1) {
                List<String> ids = new ArrayList<>(data.sourcesOfTruth());
                ids.addFirst(object.id());
                findings.add(new ModelAnalysis.Finding(ModelAnalysis.Severity.MEDIUM, "MULTIPLE_SOURCES_OF_TRUTH",
                        "La donnée « " + object.name() + " » a plusieurs sources de vérité.", ids));
            }
            if (data.flowIds().isEmpty() && data.holders().isEmpty()) {
                findings.add(finding(ModelAnalysis.Severity.LOW, "UNUSED_DATA_OBJECT",
                        "La donnée « " + object.name() + " » n'est utilisée par aucun composant ni flux.",
                        object.id()));
            }
            if (object.classification() == null) {
                findings.add(finding(ModelAnalysis.Severity.LOW, "DATA_WITHOUT_CLASSIFICATION",
                        "La donnée « " + object.name() + " » n'est pas classifiée.", object.id()));
            }
            boolean sensitive = object.classification() != null
                    && object.classification().compareTo(Classification.CONFIDENTIAL) >= 0;
            if (sensitive && data.externallyExposed()) {
                findings.add(finding(ModelAnalysis.Severity.MEDIUM, "SENSITIVE_DATA_EXPOSED_EXTERNALLY",
                        "La donnée " + object.classification() + " « " + object.name()
                                + " » atteint un composant externe.",
                        object.id()));
            }
        }
        findings.sort(Comparator.comparing(ModelAnalysis.Finding::severity));
        return findings;
    }

    private String flowLabel(Flow flow) {
        String source = components.containsKey(flow.sourceId()) ? components.get(flow.sourceId()).name()
                : flow.sourceId();
        String target = components.containsKey(flow.targetId()) ? components.get(flow.targetId()).name()
                : flow.targetId();
        String name = flow.name() == null || flow.name().isBlank() ? "" : "« " + flow.name() + " » ";
        return name + "(" + source + " → " + target + ")";
    }

    private static ModelAnalysis.Finding finding(ModelAnalysis.Severity severity, String code, String message, String id) {
        return new ModelAnalysis.Finding(severity, code, message, List.of(id));
    }

    // ---------------------------------------------------------------- statistiques

    private ModelAnalysis.Statistics statistics(
            List<ModelAnalysis.FlowInsight> flows, List<ModelAnalysis.Finding> findings) {
        return new ModelAnalysis.Statistics(
                model.zones().size(),
                model.components().size(),
                model.flows().size(),
                model.dataObjects().size(),
                model.scenarios().size(),
                count(model.components(), c -> c.type() == null ? "UNSPECIFIED" : c.type().name()),
                count(model.components(), c -> c.type() == null ? "other" : c.type().category()),
                count(model.flows(), f -> f.interaction() == null ? "UNSPECIFIED" : f.interaction().name()),
                count(flows, f -> f.scope() == null ? "UNSPECIFIED" : f.scope().name()),
                count(model.dataObjects(), d -> d.classification() == null ? "UNSPECIFIED"
                        : d.classification().name()),
                count(findings, f -> f.severity().name()),
                (int) flows.stream().filter(ModelAnalysis.FlowInsight::crossesTrustBoundary).count());
    }

    private static <T> Map<String, Integer> count(List<T> items, Function<T, String> key) {
        Map<String, Integer> counts = new TreeMap<>();
        items.forEach(i -> counts.merge(key.apply(i), 1, Integer::sum));
        return counts;
    }

    private static <T> Map<String, T> index(List<T> items, Function<T, String> id) {
        Map<String, T> map = new LinkedHashMap<>();
        items.forEach(i -> map.putIfAbsent(id.apply(i), i));
        return map;
    }
}
