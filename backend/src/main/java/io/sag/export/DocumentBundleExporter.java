package io.sag.export;

import io.sag.analysis.ModelAnalysis;
import io.sag.analysis.ModelAnalyzer;
import io.sag.catalog.Catalog;
import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.DataObject;
import io.sag.model.Flow;
import io.sag.model.Labelled;
import io.sag.model.Scenario;
import io.sag.model.Zone;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * « Document bundle » : export auto-suffisant destiné à un outil de rédaction (humain, générateur, LLM). Il contient le
 * modèle brut, une vue résolue (références remplacées par des noms, libellés des énumérations, propriétés calculées),
 * l'analyse, le vocabulaire et les diagrammes texte.
 */
public final class DocumentBundleExporter {
    public static final String FORMAT = "sag-document-bundle";
    public static final String FORMAT_VERSION = "1.0";

    private DocumentBundleExporter() {}

    public static Map<String, Object> export(ArchitectureModel model, boolean snapshotAvailable) {
        ModelIndex index = new ModelIndex(model);
        ModelAnalysis analysis = ModelAnalyzer.analyze(model);
        Map<String, ModelAnalysis.FlowInsight> flowInsights = byId(analysis.flows(), ModelAnalysis.FlowInsight::flowId);
        Map<String, ModelAnalysis.ComponentInsight> componentInsights =
                byId(analysis.components(), ModelAnalysis.ComponentInsight::componentId);
        Map<String, ModelAnalysis.DataLineage> lineage =
                byId(analysis.dataLineage(), ModelAnalysis.DataLineage::dataObjectId);

        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("format", FORMAT);
        bundle.put("formatVersion", FORMAT_VERSION);
        bundle.put("generatedAt", Instant.now().toString());
        bundle.put("readingGuide", readingGuide());
        Map<String, Object> resolved = new LinkedHashMap<>();
        resolved.put("summary", summary(model, analysis));
        resolved.put("zones", model.zones().stream().map(z -> zone(z, index)).toList());
        resolved.put("components", model.components().stream()
                .map(c -> component(c, index, componentInsights.get(c.id())))
                .toList());
        resolved.put("flows", model.flows().stream().map(f -> flow(f, index, flowInsights.get(f.id()))).toList());
        resolved.put("dataObjects", model.dataObjects().stream()
                .map(d -> data(d, index, lineage.get(d.id())))
                .toList());
        resolved.put("scenarios", model.scenarios().stream()
                .map(s -> scenario(s, index, flowInsights))
                .toList());
        bundle.put("resolved", resolved);
        bundle.put("analysis", analysis);
        bundle.put("model", model);
        bundle.put("catalog", Catalog.build());
        Map<String, Object> diagrams = new LinkedHashMap<>();
        diagrams.put("mermaid", MermaidExporter.export(model));
        diagrams.put("plantuml", PlantUmlExporter.export(model));
        diagrams.put("dot", DotExporter.export(model));
        diagrams.put("snapshot", snapshotAvailable ? "diagram.png" : null);
        bundle.put("diagrams", diagrams);
        return bundle;
    }

    static List<String> readingGuide() {
        return List.of(
                "Ce fichier décrit une architecture de système d'information destinée à être expliquée dans un document.",
                "'resolved' est la vue à utiliser pour rédiger : références remplacées par des noms, libellés en clair, propriétés calculées.",
                "'model' est le modèle source brut (identifiants) ; 'catalog' donne le sens de chaque valeur énumérée.",
                "Un flux va de 'source' vers 'target' : sens de circulation de la donnée, ou de l'appel pour une requête synchrone.",
                "Les zones sont imbriquées (fournisseur cloud > région > VPC > sous-réseau, ou domaine métier) et portent un niveau de confiance.",
                "'scope' d'un flux vaut EXTERNAL dès qu'une extrémité est hors du périmètre maîtrisé (tiers, SaaS, Internet, zone non fiable).",
                "'crossesTrustBoundary' signale un changement de niveau de confiance entre la source et la cible.",
                "Les objets de données sont transverses : 'lineage' indique leur source de vérité, leurs copies et les flux qui les transportent.",
                "Les scénarios sont des parcours ordonnés de flux : chacun peut devenir une section narrative ou un diagramme de séquence.",
                "'analysis.findings' liste les constats (risques de sécurité, manques de modélisation) classés par sévérité.",
                "'diagrams' fournit des représentations textuelles (Mermaid, PlantUML, Graphviz) ; 'snapshot' le rendu image si présent.");
    }

    private static Map<String, Object> summary(ArchitectureModel model, ModelAnalysis analysis) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("id", model.id());
        summary.put("name", model.name());
        summary.put("description", model.description());
        summary.put("version", model.version());
        summary.put("revision", model.revision());
        summary.put("updatedAt", model.updatedAt());
        summary.put("tags", model.tags());
        summary.put("context", model.context());
        summary.put("properties", model.properties());
        summary.put("statistics", analysis.statistics());
        return summary;
    }

    private static Map<String, Object> zone(Zone zone, ModelIndex index) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", zone.id());
        out.put("name", zone.name());
        out.put("kind", value(zone.kind()));
        out.put("provider", zone.provider());
        out.put("trustLevel", value(zone.trustLevel()));
        out.put("parent", ref(zone.parentId(), index.zoneName(zone.parentId())));
        out.put("path", path(zone.id(), index));
        out.put("description", zone.description());
        out.put("owner", zone.owner());
        out.put("tags", zone.tags());
        out.put("properties", zone.properties());
        out.put("components", index.componentsIn(zone.id()).stream().map(c -> ref(c.id(), c.name())).toList());
        out.put("childZones", index.childZones(zone.id()).stream().map(z -> ref(z.id(), z.name())).toList());
        return out;
    }

    private static Map<String, Object> component(
            Component c, ModelIndex index, ModelAnalysis.ComponentInsight insight) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", c.id());
        out.put("name", c.name());
        out.put("type", c.type() == null ? null : Map.of("value", c.type().name(), "label", c.type().label(),
                "category", c.type().category(), "description", c.type().description()));
        out.put("technology", c.technology());
        out.put("description", c.description());
        out.put("zone", ref(c.zoneId(), index.zoneName(c.zoneId())));
        out.put("zonePath", path(c.zoneId(), index));
        out.put("owner", c.owner());
        out.put("criticality", value(c.criticality()));
        out.put("lifecycle", value(c.lifecycle()));
        out.put("hosting", value(c.hosting()));
        out.put("external", insight.external());
        out.put("effectiveTrustLevel", value(insight.effectiveTrust()));
        out.put("maxDataClassification", value(insight.maxClassification()));
        out.put("dataUsages", c.dataUsages().stream().map(u -> {
            Map<String, Object> usage = new LinkedHashMap<>();
            usage.put("dataObject", ref(u.dataObjectId(), dataName(index, u.dataObjectId())));
            usage.put("role", value(u.role()));
            usage.put("description", u.description());
            return usage;
        }).toList());
        out.put("inboundFlows", insight.inboundFlowIds().stream()
                .map(id -> flowRef(index.flows.get(id), index, true))
                .toList());
        out.put("outboundFlows", insight.outboundFlowIds().stream()
                .map(id -> flowRef(index.flows.get(id), index, false))
                .toList());
        out.put("tags", c.tags());
        out.put("properties", c.properties());
        return out;
    }

    private static Map<String, Object> flow(Flow f, ModelIndex index, ModelAnalysis.FlowInsight insight) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", f.id());
        out.put("name", f.name());
        out.put("description", f.description());
        out.put("source", ref(f.sourceId(), index.componentName(f.sourceId())));
        out.put("target", ref(f.targetId(), index.componentName(f.targetId())));
        out.put("sentence", sentence(f, index));
        out.put("protocol", f.protocol());
        out.put("interaction", value(f.interaction()));
        out.put("bidirectional", f.bidirectional());
        out.put("scope", value(insight.scope()));
        out.put("scopeDeclared", insight.scopeDeclared());
        out.put("crossesTrustBoundary", insight.crossesTrustBoundary());
        out.put("sourceTrustLevel", value(insight.sourceTrust()));
        out.put("targetTrustLevel", value(insight.targetTrust()));
        out.put("crossedZones", insight.crossedZones().stream().map(z -> ref(z, index.zoneName(z))).toList());
        out.put("dataObjects", f.dataObjectIds().stream().map(id -> {
            DataObject d = index.data.get(id);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", id);
            data.put("name", d == null ? id : d.name());
            data.put("classification", d == null ? null : value(d.classification()));
            data.put("category", d == null ? null : value(d.category()));
            return data;
        }).toList());
        out.put("maxDataClassification", value(insight.maxClassification()));
        out.put("encryption", value(f.encryption()));
        out.put("authentication", value(f.authentication()));
        out.put("channel", f.channel());
        out.put("frequency", f.frequency());
        out.put("volume", f.volume());
        out.put("lifecycle", value(f.lifecycle()));
        out.put("tags", f.tags());
        out.put("properties", f.properties());
        return out;
    }

    private static Map<String, Object> data(DataObject d, ModelIndex index, ModelAnalysis.DataLineage lineage) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", d.id());
        out.put("name", d.name());
        out.put("description", d.description());
        out.put("category", value(d.category()));
        out.put("classification", value(d.classification()));
        out.put("owner", d.owner());
        out.put("format", d.format());
        out.put("retention", d.retention());
        out.put("regulations", d.regulations());
        out.put("tags", d.tags());
        out.put("properties", d.properties());
        Map<String, Object> l = new LinkedHashMap<>();
        l.put("sourcesOfTruth", lineage.sourcesOfTruth().stream()
                .map(id -> ref(id, index.componentName(id)))
                .toList());
        l.put("holders", lineage.holders().stream().map(h -> {
            Map<String, Object> holder = new LinkedHashMap<>();
            holder.put("component", ref(h.componentId(), index.componentName(h.componentId())));
            holder.put("role", value(h.role()));
            holder.put("description", h.description());
            return holder;
        }).toList());
        l.put("flows", lineage.flowIds().stream().map(id -> flowRef(index.flows.get(id), index, false)).toList());
        l.put("reachedComponents", lineage.reachedComponentIds().stream()
                .map(id -> ref(id, index.componentName(id)))
                .toList());
        l.put("zones", lineage.zoneIds().stream().map(id -> ref(id, index.zoneName(id))).toList());
        l.put("externallyExposed", lineage.externallyExposed());
        l.put("trustBoundaryFlows", lineage.trustBoundaryFlowIds());
        out.put("lineage", l);
        return out;
    }

    private static Map<String, Object> scenario(
            Scenario s, ModelIndex index, Map<String, ModelAnalysis.FlowInsight> insights) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", s.id());
        out.put("name", s.name());
        out.put("description", s.description());
        List<Map<String, Object>> steps = new ArrayList<>();
        int order = 1;
        for (Scenario.ScenarioStep step : s.steps()) {
            Flow f = index.flows.get(step.flowId());
            Map<String, Object> st = new LinkedHashMap<>();
            st.put("order", order++);
            st.put("flowId", step.flowId());
            st.put("description", step.description());
            if (f != null) {
                st.put("sentence", sentence(f, index));
                st.put("from", ref(f.sourceId(), index.componentName(f.sourceId())));
                st.put("to", ref(f.targetId(), index.componentName(f.targetId())));
                st.put("protocol", f.protocol());
                st.put("interaction", value(f.interaction()));
                st.put("dataObjects", f.dataObjectIds().stream().map(id -> ref(id, dataName(index, id))).toList());
                st.put("crossesTrustBoundary", insights.get(f.id()).crossesTrustBoundary());
            }
            steps.add(st);
        }
        out.put("steps", steps);
        out.put("participants", s.steps().stream()
                .map(st -> index.flows.get(st.flowId()))
                .filter(java.util.Objects::nonNull)
                .flatMap(f -> java.util.stream.Stream.of(f.sourceId(), f.targetId()))
                .distinct()
                .map(id -> ref(id, index.componentName(id)))
                .toList());
        return out;
    }

    /** Phrase descriptive d'un flux, prête à être reformulée. */
    static String sentence(Flow f, ModelIndex index) {
        StringBuilder s = new StringBuilder(index.componentName(f.sourceId()));
        s.append(f.bidirectional() ? " échange avec " : " → ").append(index.componentName(f.targetId()));
        if (f.name() != null && !f.name().isBlank()) {
            s.append(" : ").append(f.name());
        }
        List<String> details = new ArrayList<>();
        if (f.interaction() != null) {
            details.add(f.interaction().label().toLowerCase(java.util.Locale.ROOT));
        }
        if (f.protocol() != null && !f.protocol().isBlank()) {
            details.add(f.protocol());
        }
        if (f.channel() != null && !f.channel().isBlank()) {
            details.add("canal " + f.channel());
        }
        if (!details.isEmpty()) {
            s.append(" (").append(String.join(", ", details)).append(")");
        }
        if (!f.dataObjectIds().isEmpty()) {
            s.append(" — données : ").append(index.dataNames(f.dataObjectIds()));
        }
        return s.toString();
    }

    private static Map<String, Object> flowRef(Flow f, ModelIndex index, boolean inbound) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", f.id());
        out.put("name", f.name());
        String other = inbound ? f.sourceId() : f.targetId();
        out.put(inbound ? "from" : "to", ref(other, index.componentName(other)));
        out.put("protocol", f.protocol());
        out.put("interaction", f.interaction() == null ? null : f.interaction().name());
        out.put("dataObjects", f.dataObjectIds().stream().map(id -> dataName(index, id)).toList());
        return out;
    }

    private static String dataName(ModelIndex index, String id) {
        return index.data.containsKey(id) ? index.data.get(id).name() : id;
    }

    private static List<String> path(String zoneId, ModelIndex index) {
        List<String> names = new ArrayList<>();
        String current = zoneId;
        int guard = 0;
        while (current != null && index.zones.containsKey(current) && guard++ < 100) {
            names.addFirst(index.zones.get(current).name());
            current = index.zones.get(current).parentId();
        }
        return names;
    }

    private static Map<String, Object> ref(String id, String name) {
        if (id == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("name", name);
        return out;
    }

    private static Map<String, Object> value(Labelled value) {
        if (value == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("value", value.name());
        out.put("label", value.label());
        return out;
    }

    private static <T> Map<String, T> byId(List<T> items, Function<T, String> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }
}
