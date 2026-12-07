package io.sag.layout;

import static org.assertj.core.api.Assertions.assertThat;

import io.sag.model.ArchitectureModel;
import io.sag.model.Bounds;
import io.sag.model.Component;
import io.sag.model.ComponentType;
import io.sag.model.Flow;
import io.sag.model.Zone;
import io.sag.model.ZoneKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class AutoLayoutTest {

    @Test
    void placesComponentsInsideTheirZonesWithoutOverlap() {
        ArchitectureModel laid = AutoLayout.layoutAll(sample(false));
        assertConsistent(laid);
    }

    @Test
    void incrementalLayoutKeepsExistingPositionsAndGrowsZones() {
        ArchitectureModel initial = AutoLayout.layoutAll(sample(false));
        List<Component> components = new ArrayList<>(initial.components());
        components.add(component("new-1", "inner"));
        components.add(component("new-2", "inner"));
        ArchitectureModel withNew = initial.withElements(initial.zones(), components, initial.flows(),
                initial.dataObjects(), initial.scenarios());
        ArchitectureModel laid = AutoLayout.layoutMissing(withNew);
        for (Component before : initial.components()) {
            Component after = laid.components().stream().filter(c -> c.id().equals(before.id())).findFirst().orElseThrow();
            assertThat(after.layout()).isEqualTo(before.layout());
        }
        assertConsistent(laid);
    }

    private static void assertConsistent(ArchitectureModel model) {
        Map<String, Zone> zones = model.zones().stream().collect(Collectors.toMap(Zone::id, Function.identity()));
        for (Component c : model.components()) {
            assertThat(c.layout()).isNotNull();
            if (c.zoneId() != null) {
                assertThat(contains(zones.get(c.zoneId()).layout(), box(c.layout()))).as(c.id()).isTrue();
            }
        }
        for (Zone z : model.zones()) {
            if (z.parentId() != null) {
                assertThat(contains(zones.get(z.parentId()).layout(), z.layout())).as(z.id()).isTrue();
            }
        }
        for (Component a : model.components()) {
            for (Component b : model.components()) {
                if (a != b && Objects.equals(a.zoneId(), b.zoneId())) {
                    assertThat(overlap(box(a.layout()), box(b.layout()))).as(a.id() + "/" + b.id()).isFalse();
                }
            }
        }
    }

    private static ArchitectureModel sample(boolean withLayout) {
        List<Zone> zones = List.of(
                new Zone("outer", "Outer", ZoneKind.CLOUD_PROVIDER, null, null, null, null, null, null, null, null, null),
                new Zone("inner", "Inner", ZoneKind.VPC, "outer", null, null, null, null, null, null, null, null),
                new Zone("other", "Other", ZoneKind.ON_PREMISE, null, null, null, null, null, null, null, null, null));
        List<Component> components = List.of(component("a", "outer"), component("b", "inner"),
                component("c", "inner"), component("d", "other"), component("e", null));
        List<Flow> flows = List.of(flow("a", "b"), flow("b", "c"), flow("c", "d"));
        return new ArchitectureModel("m", "M", null, null, 0, null, null, null, null, null, zones, components, flows,
                null, null);
    }

    private static Component component(String id, String zone) {
        return new Component(id, id, ComponentType.MICROSERVICE, null, zone, null, null, null, null, null, null, null,
                null, null);
    }

    private static Flow flow(String from, String to) {
        return new Flow(from + to, null, from, to, null, null, null, false, null, null, null, null, null, null, null,
                null, null, null, null);
    }

    private static Bounds box(Bounds b) {
        return Bounds.of(b.x(), b.y(), AutoLayout.COMPONENT_WIDTH, AutoLayout.COMPONENT_HEIGHT);
    }

    private static boolean contains(Bounds outer, Bounds inner) {
        return inner.x() >= outer.x() && inner.y() >= outer.y()
                && inner.x() + inner.width() <= outer.x() + outer.width()
                && inner.y() + inner.height() <= outer.y() + outer.height();
    }

    private static boolean overlap(Bounds a, Bounds b) {
        return a.x() < b.x() + b.width() && b.x() < a.x() + a.width()
                && a.y() < b.y() + b.height() && b.y() < a.y() + a.height();
    }
}
