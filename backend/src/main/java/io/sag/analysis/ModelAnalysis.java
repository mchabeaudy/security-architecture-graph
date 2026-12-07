package io.sag.analysis;

import io.sag.model.Classification;
import io.sag.model.DataRole;
import io.sag.model.FlowScope;
import io.sag.model.TrustLevel;
import io.sag.model.ZoneKind;
import java.util.List;
import java.util.Map;

/** Résultat de l'analyse d'un modèle (toutes les références sont des identifiants d'éléments du modèle). */
public record ModelAnalysis(
        Statistics statistics,
        List<ValidationIssue> validationIssues,
        List<Finding> findings,
        List<FlowInsight> flows,
        List<ComponentInsight> components,
        List<DataLineage> dataLineage,
        List<ZoneNode> zoneTree) {

    public enum Severity {
        HIGH,
        MEDIUM,
        LOW,
        INFO
    }

    /** Constat de l'analyse : risque de sécurité, manque de modélisation ou information notable. */
    public record Finding(Severity severity, String code, String message, List<String> elementIds) {}

    public record Statistics(
            int zones,
            int components,
            int flows,
            int dataObjects,
            int scenarios,
            Map<String, Integer> componentsByType,
            Map<String, Integer> componentsByCategory,
            Map<String, Integer> flowsByInteraction,
            Map<String, Integer> flowsByScope,
            Map<String, Integer> dataObjectsByClassification,
            Map<String, Integer> findingsBySeverity,
            int trustBoundaryCrossings) {}

    /**
     * Propriétés calculées d'un flux. {@code scope} est la portée déclarée, ou à défaut déduite ({@code scopeDeclared}
     * l'indique). {@code crossedZones} : zones quittées puis entrées, hors ancêtres communs.
     */
    public record FlowInsight(
            String flowId,
            FlowScope scope,
            boolean scopeDeclared,
            boolean crossesTrustBoundary,
            TrustLevel sourceTrust,
            TrustLevel targetTrust,
            List<String> sourceZonePath,
            List<String> targetZonePath,
            Classification maxClassification,
            List<String> dataCategories,
            List<String> crossedZones) {}

    public record ComponentInsight(
            String componentId,
            List<String> zonePath,
            TrustLevel effectiveTrust,
            boolean external,
            List<String> inboundFlowIds,
            List<String> outboundFlowIds,
            List<String> dataObjectIds,
            Classification maxClassification) {}

    public record DataHolder(String componentId, DataRole role, String description) {}

    /** Traçabilité d'un objet de données : où il est maîtrisé, stocké, par quels flux il circule et jusqu'où. */
    public record DataLineage(
            String dataObjectId,
            List<String> sourcesOfTruth,
            List<DataHolder> holders,
            List<String> flowIds,
            List<String> reachedComponentIds,
            List<String> zoneIds,
            boolean externallyExposed,
            List<String> trustBoundaryFlowIds) {}

    public record ZoneNode(
            String zoneId,
            String name,
            ZoneKind kind,
            TrustLevel trustLevel,
            List<String> componentIds,
            List<ZoneNode> children) {}
}
