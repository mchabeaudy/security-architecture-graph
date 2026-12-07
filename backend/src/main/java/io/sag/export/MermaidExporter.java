package io.sag.export;

import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.Flow;
import io.sag.model.InteractionStyle;
import io.sag.model.Zone;

/** Export Mermaid (flowchart) : zones en sous-graphes imbriqués, formes selon le type, traits selon l'interaction. */
public final class MermaidExporter {
    private MermaidExporter() {}

    public static String export(ArchitectureModel model) {
        ModelIndex index = new ModelIndex(model);
        StringBuilder out = new StringBuilder("flowchart LR\n");
        writeContainer(index, null, out, "  ");
        for (Flow flow : model.flows()) {
            String label = index.flowLabel(flow);
            String arrow = arrow(flow);
            out.append("  ").append(ModelIndex.safeId(flow.sourceId())).append(' ').append(arrow);
            if (!label.isEmpty()) {
                out.append("|\"").append(escape(label)).append("\"|");
            }
            out.append(' ').append(ModelIndex.safeId(flow.targetId())).append('\n');
        }
        out.append("  classDef external fill:#fdecea,stroke:#c0392b\n");
        out.append("  classDef data fill:#e8f4fd,stroke:#2471a3\n");
        out.append("  classDef messaging fill:#fef5e7,stroke:#b9770e\n");
        out.append("  classDef legacy fill:#eeeeee,stroke:#616a6b,stroke-dasharray: 4 3\n");
        for (Component component : model.components()) {
            String cssClass = cssClass(component);
            if (cssClass != null) {
                out.append("  class ").append(ModelIndex.safeId(component.id())).append(' ').append(cssClass)
                        .append('\n');
            }
        }
        return out.toString();
    }

    private static void writeContainer(ModelIndex index, String zoneId, StringBuilder out, String indent) {
        for (Component component : index.componentsIn(zoneId)) {
            out.append(indent).append(ModelIndex.safeId(component.id())).append(shape(component)).append('\n');
        }
        for (Zone zone : index.childZones(zoneId)) {
            out.append(indent).append("subgraph ").append(ModelIndex.safeId(zone.id())).append("[\"")
                    .append(escape(zone.name()))
                    .append(zone.kind() == null ? "" : " (" + zone.kind().label() + ")")
                    .append("\"]\n");
            writeContainer(index, zone.id(), out, indent + "  ");
            out.append(indent).append("end\n");
        }
    }

    private static String shape(Component c) {
        String text = "\"" + escape(c.name()) + (c.technology() == null || c.technology().isBlank() ? ""
                : "<br/><small>" + escape(c.technology()) + "</small>") + "\"";
        if (c.type() == null) {
            return "[" + text + "]";
        }
        return switch (c.type()) {
            case USER, EXTERNAL_ACTOR -> "([" + text + "])";
            case RELATIONAL_DB, DOCUMENT_DB, KEY_VALUE_DB, GRAPH_DB, TIME_SERIES_DB, DATA_WAREHOUSE, CACHE,
                    SEARCH_ENGINE -> "[(" + text + ")]";
            case DATA_LAKE, OBJECT_STORAGE, FILE_SHARE -> "[/" + text + "/]";
            case MESSAGE_BROKER, QUEUE, TOPIC, EVENT_BUS, ESB -> "[[" + text + "]]";
            case API_GATEWAY, LOAD_BALANCER, FIREWALL, CDN, VPN_GATEWAY -> "{{" + text + "}}";
            default -> "[" + text + "]";
        };
    }

    private static String arrow(Flow flow) {
        InteractionStyle style = flow.interaction();
        String arrow;
        if (style == InteractionStyle.ASYNC_EVENT || style == InteractionStyle.ASYNC_MESSAGE
                || style == InteractionStyle.STREAMING) {
            arrow = "-.->";
        } else if (style == InteractionStyle.BATCH || style == InteractionStyle.FILE_TRANSFER
                || style == InteractionStyle.REPLICATION) {
            arrow = "==>";
        } else {
            arrow = "-->";
        }
        if (flow.bidirectional()) {
            arrow = "<" + arrow;
        }
        return arrow;
    }

    private static String cssClass(Component c) {
        if (c.type() == null) {
            return null;
        }
        if (c.lifecycle() == io.sag.model.Lifecycle.LEGACY || c.lifecycle() == io.sag.model.Lifecycle.DEPRECATED
                || c.type() == io.sag.model.ComponentType.LEGACY_APP
                || c.type() == io.sag.model.ComponentType.MAINFRAME) {
            return "legacy";
        }
        if (c.type().isExternal()) {
            return "external";
        }
        if (c.type().isDataStore()) {
            return "data";
        }
        if (c.type().isMessaging()) {
            return "messaging";
        }
        return null;
    }

    static String escape(String value) {
        return value == null ? "" : value.replace("\"", "#quot;").replace("\n", " ");
    }
}
