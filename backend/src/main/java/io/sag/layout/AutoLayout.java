package io.sag.layout;

import io.sag.model.ArchitectureModel;
import io.sag.model.Bounds;
import io.sag.model.Component;
import io.sag.model.Flow;
import io.sag.model.Zone;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Placement automatique des zones et composants sur le canevas (coordonnées absolues).
 *
 * <p>Les zones sont des conteneurs : leur contenu (composants puis sous-zones) est rangé par étagères, les composants
 * étant triés selon leur rang dans le graphe des flux (les émetteurs avant les récepteurs). Le mode incrémental ne
 * place que les éléments sans position, sous le contenu existant de leur conteneur, en agrandissant les zones parentes.
 */
public final class AutoLayout {
    public static final double COMPONENT_WIDTH = 190;
    public static final double COMPONENT_HEIGHT = 76;
    static final double GAP = 50;
    static final double PADDING = 30;
    static final double HEADER = 46;
    static final double MIN_ZONE_WIDTH = 260;
    static final double MIN_ZONE_HEIGHT = 150;
    static final double ORIGIN = 40;

    private final ArchitectureModel model;
    private final Map<String, Zone> zones = new LinkedHashMap<>();
    private final Map<String, Rect> rects = new HashMap<>();
    private final Map<String, Integer> ranks;
    private Set<String> pending;
    private final Map<String, Pack> packs = new HashMap<>();

    private AutoLayout(ArchitectureModel model) {
        this.model = model;
        model.zones().forEach(z -> zones.put(z.id(), z));
        this.ranks = ranks(model);
    }

    /** Recalcule la position de tous les éléments. */
    public static ArchitectureModel layoutAll(ArchitectureModel model) {
        AutoLayout layout = new AutoLayout(model);
        layout.pending = new HashSet<>();
        model.zones().forEach(z -> layout.pending.add(z.id()));
        model.components().forEach(c -> layout.pending.add(c.id()));
        layout.run();
        return layout.apply();
    }

    /** Place uniquement les éléments sans position ; ne touche pas aux autres (hors agrandissement des zones). */
    public static ArchitectureModel layoutMissing(ArchitectureModel model) {
        boolean nothingMissing = model.zones().stream().allMatch(z -> z.layout() != null)
                && model.components().stream().allMatch(c -> c.layout() != null);
        if (nothingMissing) {
            return model;
        }
        boolean nothingPlaced = model.zones().stream().allMatch(z -> z.layout() == null)
                && model.components().stream().allMatch(c -> c.layout() == null);
        if (nothingPlaced) {
            return layoutAll(model);
        }
        AutoLayout layout = new AutoLayout(model);
        layout.pending = new HashSet<>();
        for (Zone zone : model.zones()) {
            if (zone.layout() == null) {
                layout.pending.add(zone.id());
            } else {
                layout.rects.put(zone.id(), Rect.of(zone.layout(), MIN_ZONE_WIDTH, MIN_ZONE_HEIGHT));
            }
        }
        for (Component component : model.components()) {
            if (component.layout() == null) {
                layout.pending.add(component.id());
            } else {
                layout.rects.put(component.id(), Rect.of(component.layout(), COMPONENT_WIDTH, COMPONENT_HEIGHT));
            }
        }
        layout.run();
        return layout.apply();
    }

    private void run() {
        // Conteneurs déjà placés (ou la racine) qui reçoivent au moins un élément à placer.
        List<String> containers = new ArrayList<>();
        containers.add(null);
        model.zones().stream().filter(z -> !pending.contains(z.id())).forEach(z -> containers.add(z.id()));
        for (String container : containers) {
            Pack pack = pack(container);
            if (pack.items.isEmpty()) {
                continue;
            }
            double originX;
            double originY;
            Rect containerRect = container == null ? null : rects.get(container);
            double bottom = placedChildrenBottom(container);
            if (containerRect == null) {
                originX = ORIGIN;
                originY = Double.isNaN(bottom) ? ORIGIN : bottom + GAP * 1.5;
            } else {
                originX = containerRect.x + PADDING;
                originY = Double.isNaN(bottom) ? containerRect.y + HEADER : bottom + GAP;
            }
            place(pack, originX, originY);
            if (container != null) {
                growToFit(container);
            }
        }
    }

    /** Bas du contenu déjà placé d'un conteneur, NaN s'il est vide. */
    private double placedChildrenBottom(String container) {
        double bottom = Double.NaN;
        for (Zone zone : model.zones()) {
            if (Objects.equals(zone.parentId(), container) && !pending.contains(zone.id()) && rects.containsKey(zone.id())) {
                bottom = max(bottom, rects.get(zone.id()).bottom());
            }
        }
        for (Component component : model.components()) {
            if (Objects.equals(component.zoneId(), container) && !pending.contains(component.id())
                    && rects.containsKey(component.id())) {
                bottom = max(bottom, rects.get(component.id()).bottom());
            }
        }
        return bottom;
    }

    private static double max(double current, double value) {
        return Double.isNaN(current) ? value : Math.max(current, value);
    }

    /** Agrandit une zone (et ses ancêtres) pour contenir tous ses enfants. */
    private void growToFit(String zoneId) {
        String current = zoneId;
        while (current != null) {
            Rect rect = rects.get(current);
            if (rect == null) {
                return;
            }
            for (Zone zone : model.zones()) {
                if (current.equals(zone.parentId()) && rects.containsKey(zone.id())) {
                    rect.include(rects.get(zone.id()), PADDING);
                }
            }
            for (Component component : model.components()) {
                if (current.equals(component.zoneId()) && rects.containsKey(component.id())) {
                    rect.include(rects.get(component.id()), PADDING);
                }
            }
            current = zones.get(current).parentId();
        }
    }

    /** Rangement du contenu en attente d'un conteneur (récursif pour les sous-zones en attente). */
    private Pack pack(String container) {
        String key = String.valueOf(container);
        Pack cached = packs.get(key);
        if (cached != null) {
            return cached;
        }
        {
            List<Item> items = new ArrayList<>();
            model.components().stream()
                    .filter(c -> Objects.equals(c.zoneId(), container) && pending.contains(c.id()))
                    .sorted(Comparator.comparing((Component c) -> ranks.getOrDefault(c.id(), 0))
                            .thenComparing(c -> model.components().indexOf(c)))
                    .forEach(c -> items.add(new Item(c.id(), COMPONENT_WIDTH, COMPONENT_HEIGHT, null)));
            model.zones().stream()
                    .filter(z -> Objects.equals(z.parentId(), container) && pending.contains(z.id()))
                    .forEach(z -> {
                        Pack inner = pack(z.id());
                        double width = Math.max(MIN_ZONE_WIDTH, inner.width + 2 * PADDING);
                        double height = Math.max(MIN_ZONE_HEIGHT, inner.height + HEADER + PADDING);
                        items.add(new Item(z.id(), width, height, inner));
                    });
            Pack pack = shelf(items, container == null);
            packs.put(key, pack);
            return pack;
        }
    }

    private static Pack shelf(List<Item> items, boolean root) {
        Pack pack = new Pack(items);
        if (items.isEmpty()) {
            return pack;
        }
        double area = items.stream().mapToDouble(i -> (i.width + GAP) * (i.height + GAP)).sum();
        double widest = items.stream().mapToDouble(i -> i.width).max().orElse(0);
        double maxWidth = Math.max(widest, Math.sqrt(area) * (root ? 1.8 : 1.5));
        double x = 0;
        double y = 0;
        double rowHeight = 0;
        boolean previousWasComponent = true;
        for (Item item : items) {
            boolean isComponent = item.inner == null;
            // Les sous-zones commencent sur une nouvelle ligne, sous les composants.
            boolean newRowForZones = !isComponent && previousWasComponent && x > 0;
            if ((x > 0 && x + item.width > maxWidth) || newRowForZones) {
                x = 0;
                y += rowHeight + GAP;
                rowHeight = 0;
            }
            item.relX = x;
            item.relY = y;
            x += item.width + GAP;
            rowHeight = Math.max(rowHeight, item.height);
            pack.width = Math.max(pack.width, item.relX + item.width);
            previousWasComponent = isComponent;
        }
        pack.height = y + rowHeight;
        return pack;
    }

    private void place(Pack pack, double originX, double originY) {
        for (Item item : pack.items) {
            Rect rect = new Rect(originX + item.relX, originY + item.relY, item.width, item.height);
            rects.put(item.id, rect);
            if (item.inner != null) {
                place(item.inner, rect.x + PADDING, rect.y + HEADER);
            }
        }
    }

    private ArchitectureModel apply() {
        List<Zone> newZones = model.zones().stream()
                .map(z -> rects.containsKey(z.id()) ? z.withLayout(rects.get(z.id()).toBounds(true)) : z)
                .toList();
        List<Component> newComponents = model.components().stream()
                .map(c -> pending.contains(c.id()) && rects.containsKey(c.id())
                        ? c.withLayout(rects.get(c.id()).toBounds(false))
                        : c)
                .toList();
        return model.withElements(newZones, newComponents, model.flows(), model.dataObjects(), model.scenarios());
    }

    /** Rang de chaque composant : longueur du plus long chemin entrant dans le graphe des flux (cycles bornés). */
    static Map<String, Integer> ranks(ArchitectureModel model) {
        Map<String, Integer> ranks = new HashMap<>();
        int limit = model.components().size();
        for (int iteration = 0; iteration < limit; iteration++) {
            boolean changed = false;
            for (Flow flow : model.flows()) {
                if (flow.sourceId() == null || flow.targetId() == null || flow.sourceId().equals(flow.targetId())) {
                    continue;
                }
                int candidate = Math.min(limit, ranks.getOrDefault(flow.sourceId(), 0) + 1);
                if (candidate > ranks.getOrDefault(flow.targetId(), 0)) {
                    ranks.put(flow.targetId(), candidate);
                    changed = true;
                }
            }
            if (!changed) {
                break;
            }
        }
        return ranks;
    }

    private static final class Item {
        final String id;
        final double width;
        final double height;
        final Pack inner;
        double relX;
        double relY;

        Item(String id, double width, double height, Pack inner) {
            this.id = id;
            this.width = width;
            this.height = height;
            this.inner = inner;
        }
    }

    private static final class Pack {
        final List<Item> items;
        double width;
        double height;

        Pack(List<Item> items) {
            this.items = items;
        }
    }

    private static final class Rect {
        double x;
        double y;
        double width;
        double height;

        Rect(double x, double y, double width, double height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        static Rect of(Bounds bounds, double defaultWidth, double defaultHeight) {
            return new Rect(bounds.x(), bounds.y(), bounds.width() == null ? defaultWidth : bounds.width(),
                    bounds.height() == null ? defaultHeight : bounds.height());
        }

        double bottom() {
            return y + height;
        }

        void include(Rect child, double padding) {
            width = Math.max(width, child.x + child.width + padding - x);
            height = Math.max(height, child.y + child.height + padding - y);
        }

        Bounds toBounds(boolean withSize) {
            double rx = Math.round(x);
            double ry = Math.round(y);
            return withSize ? Bounds.of(rx, ry, Math.round(width), Math.round(height)) : Bounds.at(rx, ry);
        }
    }
}
