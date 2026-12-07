package io.sag.export;

import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.Flow;
import io.sag.model.InteractionStyle;
import io.sag.model.Zone;

/** Export PlantUML (diagramme de composants) : zones en rectangles/cadres imbriqués. */
public final class PlantUmlExporter {
    private PlantUmlExporter() {}

    public static String export(ArchitectureModel model) {
        ModelIndex index = new ModelIndex(model);
        StringBuilder out = new StringBuilder("@startuml\n");
        out.append("title ").append(clean(model.name())).append('\n');
        out.append("left to right direction\nskinparam componentStyle rectangle\nskinparam shadowing false\n");
        writeContainer(index, null, out, "");
        for (Flow flow : model.flows()) {
            String arrow = flow.interaction() == InteractionStyle.ASYNC_EVENT
                    || flow.interaction() == InteractionStyle.ASYNC_MESSAGE
                    || flow.interaction() == InteractionStyle.STREAMING ? "..>" : "-->";
            if (flow.bidirectional()) {
                arrow = "<" + arrow;
            }
            out.append(ModelIndex.safeId(flow.sourceId())).append(' ').append(arrow).append(' ')
                    .append(ModelIndex.safeId(flow.targetId()));
            String label = index.flowLabel(flow);
            if (!flow.dataObjectIds().isEmpty()) {
                label += (label.isEmpty() ? "" : "\\n") + index.dataNames(flow.dataObjectIds());
            }
            if (!label.isEmpty()) {
                out.append(" : ").append(clean(label));
            }
            out.append('\n');
        }
        out.append("@enduml\n");
        return out.toString();
    }

    private static void writeContainer(ModelIndex index, String zoneId, StringBuilder out, String indent) {
        for (Component c : index.componentsIn(zoneId)) {
            out.append(indent).append(keyword(c)).append(" \"").append(clean(c.name()));
            if (c.technology() != null && !c.technology().isBlank()) {
                out.append("\\n<size:10>").append(clean(c.technology())).append("</size>");
            }
            out.append("\" as ").append(ModelIndex.safeId(c.id())).append('\n');
        }
        for (Zone zone : index.childZones(zoneId)) {
            String keyword = zone.kind() == io.sag.model.ZoneKind.CLOUD_PROVIDER
                    || zone.kind() == io.sag.model.ZoneKind.INTERNET ? "cloud" : "rectangle";
            out.append(indent).append(keyword).append(" \"").append(clean(zone.name()));
            if (zone.kind() != null) {
                out.append("\\n<size:10>").append(clean(zone.kind().label())).append("</size>");
            }
            out.append("\" as ").append(ModelIndex.safeId(zone.id())).append(" {\n");
            writeContainer(index, zone.id(), out, indent + "  ");
            out.append(indent).append("}\n");
        }
    }

    private static String keyword(Component c) {
        if (c.type() == null) {
            return "component";
        }
        return switch (c.type()) {
            case USER, EXTERNAL_ACTOR -> "actor";
            case RELATIONAL_DB, DOCUMENT_DB, KEY_VALUE_DB, GRAPH_DB, TIME_SERIES_DB, DATA_WAREHOUSE, CACHE,
                    SEARCH_ENGINE -> "database";
            case DATA_LAKE, OBJECT_STORAGE, FILE_SHARE -> "storage";
            case MESSAGE_BROKER, QUEUE, TOPIC, EVENT_BUS, ESB -> "queue";
            case SAAS, EXTERNAL_SYSTEM -> "cloud";
            case MOBILE_APP, WEB_APP -> "boundary";
            default -> "component";
        };
    }

    private static String clean(String value) {
        return value == null ? "" : value.replace("\"", "'").replace("\n", " ");
    }
}
