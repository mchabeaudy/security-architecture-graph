package io.sag.export;

import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.Flow;
import io.sag.model.InteractionStyle;
import io.sag.model.Zone;

/** Export Graphviz DOT : zones en clusters imbriqués. */
public final class DotExporter {
    private DotExporter() {}

    public static String export(ArchitectureModel model) {
        ModelIndex index = new ModelIndex(model);
        StringBuilder out = new StringBuilder("digraph architecture {\n");
        out.append("  graph [rankdir=LR, compound=true, fontname=\"Helvetica\", label=\"")
                .append(escape(model.name())).append("\", labelloc=t];\n");
        out.append("  node [fontname=\"Helvetica\", fontsize=11, style=\"rounded,filled\", fillcolor=\"#ffffff\"];\n");
        out.append("  edge [fontname=\"Helvetica\", fontsize=9];\n");
        writeContainer(index, null, out, "  ");
        for (Flow flow : model.flows()) {
            out.append("  ").append(ModelIndex.safeId(flow.sourceId())).append(" -> ")
                    .append(ModelIndex.safeId(flow.targetId())).append(" [label=\"")
                    .append(escape(index.flowLabel(flow))).append('"');
            InteractionStyle style = flow.interaction();
            if (style == InteractionStyle.ASYNC_EVENT || style == InteractionStyle.ASYNC_MESSAGE
                    || style == InteractionStyle.STREAMING) {
                out.append(", style=dashed");
            } else if (style == InteractionStyle.BATCH || style == InteractionStyle.FILE_TRANSFER) {
                out.append(", style=bold");
            }
            if (flow.bidirectional()) {
                out.append(", dir=both");
            }
            out.append("];\n");
        }
        out.append("}\n");
        return out.toString();
    }

    private static void writeContainer(ModelIndex index, String zoneId, StringBuilder out, String indent) {
        for (Component c : index.componentsIn(zoneId)) {
            out.append(indent).append(ModelIndex.safeId(c.id())).append(" [label=\"").append(escape(c.name()));
            if (c.technology() != null && !c.technology().isBlank()) {
                out.append("\\n").append(escape(c.technology()));
            }
            out.append("\", shape=").append(shape(c)).append("];\n");
        }
        for (Zone zone : index.childZones(zoneId)) {
            out.append(indent).append("subgraph cluster_").append(ModelIndex.safeId(zone.id())).append(" {\n");
            out.append(indent).append("  label=\"").append(escape(zone.name())).append("\"; style=dashed;\n");
            writeContainer(index, zone.id(), out, indent + "  ");
            out.append(indent).append("}\n");
        }
    }

    private static String shape(Component c) {
        if (c.type() == null) {
            return "box";
        }
        if (c.type().isDataStore()) {
            return "cylinder";
        }
        if (c.type().isMessaging()) {
            return "cds";
        }
        return switch (c.type()) {
            case USER, EXTERNAL_ACTOR -> "ellipse";
            case API_GATEWAY, LOAD_BALANCER, FIREWALL, CDN, VPN_GATEWAY -> "hexagon";
            default -> "box";
        };
    }

    private static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}
