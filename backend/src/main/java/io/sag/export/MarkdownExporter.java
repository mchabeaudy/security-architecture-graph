package io.sag.export;

import io.sag.analysis.ModelAnalysis;
import io.sag.analysis.ModelAnalyzer;
import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.DataObject;
import io.sag.model.Flow;
import io.sag.model.Labelled;
import io.sag.model.ModelContext;
import io.sag.model.Scenario;
import io.sag.model.Zone;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Export Markdown structuré : trame factuelle d'un dossier d'architecture (à enrichir par l'outil de rédaction). */
public final class MarkdownExporter {
    private MarkdownExporter() {}

    public static String export(ArchitectureModel model, boolean snapshotAvailable) {
        ModelIndex index = new ModelIndex(model);
        ModelAnalysis analysis = ModelAnalyzer.analyze(model);
        Map<String, ModelAnalysis.FlowInsight> insights = analysis.flows().stream()
                .collect(Collectors.toMap(ModelAnalysis.FlowInsight::flowId, Function.identity()));
        StringBuilder md = new StringBuilder();
        md.append("# ").append(model.name()).append("\n\n");
        if (model.version() != null) {
            md.append("_Version ").append(model.version()).append("_ — ");
        }
        md.append("_révision ").append(model.revision()).append(", mise à jour ").append(model.updatedAt())
                .append("_\n\n");
        if (notBlank(model.description())) {
            md.append(model.description()).append("\n\n");
        }

        ModelContext ctx = model.context();
        md.append("## 1. Contexte\n\n");
        line(md, "Objectif", ctx.purpose());
        line(md, "Périmètre", ctx.scope());
        bullets(md, "Parties prenantes", ctx.stakeholders());
        bullets(md, "Hypothèses", ctx.assumptions());
        bullets(md, "Contraintes", ctx.constraints());
        bullets(md, "Glossaire", ctx.glossary());
        md.append('\n');

        md.append("## 2. Vue d'ensemble\n\n");
        if (snapshotAvailable) {
            md.append("![Diagramme](diagram.png)\n\n");
        }
        md.append("```mermaid\n").append(MermaidExporter.export(model)).append("```\n\n");
        ModelAnalysis.Statistics stats = analysis.statistics();
        md.append("| Zones | Composants | Flux | Données | Scénarios | Franchissements de frontière |\n")
                .append("|---|---|---|---|---|---|\n")
                .append("| ").append(stats.zones()).append(" | ").append(stats.components()).append(" | ")
                .append(stats.flows()).append(" | ").append(stats.dataObjects()).append(" | ")
                .append(stats.scenarios()).append(" | ").append(stats.trustBoundaryCrossings()).append(" |\n\n");

        md.append("## 3. Zones et hébergement\n\n");
        writeZones(md, index, null, 0);
        List<Component> unzoned = index.componentsIn(null);
        if (!unzoned.isEmpty()) {
            md.append("- **Hors zone** : ").append(unzoned.stream().map(Component::name).collect(Collectors.joining(", ")))
                    .append('\n');
        }
        md.append('\n');

        md.append("## 4. Composants\n\n");
        md.append("| Composant | Type | Technologie | Zone | Responsable | Criticité | Cycle de vie | Hébergement |\n")
                .append("|---|---|---|---|---|---|---|---|\n");
        for (Component c : model.components()) {
            md.append("| ").append(cell(c.name())).append(" | ").append(label(c.type())).append(" | ")
                    .append(cell(c.technology())).append(" | ").append(cell(index.zoneName(c.zoneId()))).append(" | ")
                    .append(cell(c.owner())).append(" | ").append(label(c.criticality())).append(" | ")
                    .append(label(c.lifecycle())).append(" | ").append(label(c.hosting())).append(" |\n");
        }
        md.append('\n');
        for (Component c : model.components()) {
            if (notBlank(c.description()) || !c.dataUsages().isEmpty()) {
                md.append("### ").append(c.name()).append("\n\n");
                if (notBlank(c.description())) {
                    md.append(c.description()).append("\n\n");
                }
                c.dataUsages().forEach(u -> md.append("- ").append(label(u.role())).append(" : ")
                        .append(index.dataNames(List.of(u.dataObjectId())))
                        .append(notBlank(u.description()) ? " — " + u.description() : "").append('\n'));
                md.append('\n');
            }
        }

        md.append("## 5. Flux de données\n\n");
        md.append("| Flux | Source | Cible | Interaction | Protocole | Données | Portée | Chiffrement | Authentification |"
                + " Frontière |\n|---|---|---|---|---|---|---|---|---|---|\n");
        for (Flow f : model.flows()) {
            ModelAnalysis.FlowInsight insight = insights.get(f.id());
            md.append("| ").append(cell(f.name() == null ? f.id() : f.name())).append(" | ")
                    .append(cell(index.componentName(f.sourceId()))).append(" | ")
                    .append(cell(index.componentName(f.targetId()))).append(" | ").append(label(f.interaction()))
                    .append(" | ").append(cell(f.protocol())).append(" | ").append(cell(index.dataNames(f.dataObjectIds())))
                    .append(" | ").append(label(insight.scope())).append(" | ").append(label(f.encryption()))
                    .append(" | ").append(label(f.authentication())).append(" | ")
                    .append(insight.crossesTrustBoundary() ? "oui" : "").append(" |\n");
        }
        md.append('\n');

        md.append("## 6. Données\n\n");
        md.append("| Donnée | Catégorie | Classification | Responsable | Réglementations | Source de vérité |\n")
                .append("|---|---|---|---|---|---|\n");
        Map<String, ModelAnalysis.DataLineage> lineage = analysis.dataLineage().stream()
                .collect(Collectors.toMap(ModelAnalysis.DataLineage::dataObjectId, Function.identity()));
        for (DataObject d : model.dataObjects()) {
            ModelAnalysis.DataLineage l = lineage.get(d.id());
            md.append("| ").append(cell(d.name())).append(" | ").append(label(d.category())).append(" | ")
                    .append(label(d.classification())).append(" | ").append(cell(d.owner())).append(" | ")
                    .append(cell(String.join(", ", d.regulations()))).append(" | ")
                    .append(cell(l.sourcesOfTruth().stream().map(index::componentName).collect(Collectors.joining(", "))))
                    .append(" |\n");
        }
        md.append('\n');
        for (DataObject d : model.dataObjects()) {
            ModelAnalysis.DataLineage l = lineage.get(d.id());
            md.append("### Cycle de vie : ").append(d.name()).append("\n\n");
            if (notBlank(d.description())) {
                md.append(d.description()).append("\n\n");
            }
            l.holders().forEach(h -> md.append("- ").append(label(h.role())).append(" : ")
                    .append(index.componentName(h.componentId())).append('\n'));
            l.flowIds().forEach(id -> md.append("- Circule : ")
                    .append(DocumentBundleExporter.sentence(index.flows.get(id), index)).append('\n'));
            if (l.externallyExposed()) {
                md.append("- **Atteint un composant externe.**\n");
            }
            md.append('\n');
        }

        md.append("## 7. Scénarios\n\n");
        for (Scenario s : model.scenarios()) {
            md.append("### ").append(s.name()).append("\n\n");
            if (notBlank(s.description())) {
                md.append(s.description()).append("\n\n");
            }
            int order = 1;
            StringBuilder sequence = new StringBuilder("```mermaid\nsequenceDiagram\n");
            for (Scenario.ScenarioStep step : s.steps()) {
                Flow f = index.flows.get(step.flowId());
                if (f == null) {
                    continue;
                }
                md.append(order++).append(". ").append(DocumentBundleExporter.sentence(f, index));
                if (notBlank(step.description())) {
                    md.append(" — ").append(step.description());
                }
                md.append('\n');
                String arrow = f.interaction() != null && f.interaction().name().startsWith("ASYNC") ? "-)" : "->>";
                sequence.append("  ").append(participant(index.componentName(f.sourceId()))).append(arrow)
                        .append(participant(index.componentName(f.targetId()))).append(": ")
                        .append(notBlank(f.name()) ? f.name() : (f.protocol() == null ? "" : f.protocol()))
                        .append('\n');
            }
            md.append('\n').append(sequence).append("```\n\n");
        }

        md.append("## 8. Constats de l'analyse\n\n");
        if (analysis.findings().isEmpty()) {
            md.append("Aucun constat.\n");
        }
        for (ModelAnalysis.Finding finding : analysis.findings()) {
            md.append("- **").append(finding.severity()).append("** `").append(finding.code()).append("` — ")
                    .append(finding.message()).append('\n');
        }
        return md.toString();
    }

    private static void writeZones(StringBuilder md, ModelIndex index, String parent, int depth) {
        for (Zone zone : index.childZones(parent)) {
            md.append("  ".repeat(depth)).append("- **").append(zone.name()).append("**");
            md.append(" (").append(label(zone.kind()));
            if (notBlank(zone.provider())) {
                md.append(", ").append(zone.provider());
            }
            if (zone.trustLevel() != null) {
                md.append(", confiance : ").append(zone.trustLevel().label());
            }
            md.append(")");
            List<Component> components = index.componentsIn(zone.id());
            if (!components.isEmpty()) {
                md.append(" : ").append(components.stream().map(Component::name).collect(Collectors.joining(", ")));
            }
            md.append('\n');
            writeZones(md, index, zone.id(), depth + 1);
        }
    }

    private static String participant(String name) {
        return name.replaceAll("[^\\p{L}\\p{N}_ ]", "").trim().replace(' ', '_');
    }

    private static void line(StringBuilder md, String title, String value) {
        if (notBlank(value)) {
            md.append("**").append(title).append("** : ").append(value).append("\n\n");
        }
    }

    private static void bullets(StringBuilder md, String title, List<String> values) {
        if (!values.isEmpty()) {
            md.append("**").append(title).append("** :\n\n");
            values.forEach(v -> md.append("- ").append(v).append('\n'));
            md.append('\n');
        }
    }

    private static String label(Labelled value) {
        return value == null ? "" : value.label();
    }

    private static String cell(String value) {
        return value == null ? "" : value.replace("|", "\\|").replace("\n", " ");
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
