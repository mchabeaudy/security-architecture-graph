package io.sag.storage;

import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.DataObject;
import io.sag.model.Flow;
import io.sag.model.Scenario;
import io.sag.model.Zone;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Description générique d'une collection d'éléments du modèle, pour les opérations unitaires de l'API. */
public record ElementKind<T>(
        String path,
        String prefix,
        Class<T> type,
        Function<ArchitectureModel, List<T>> list,
        BiFunction<ArchitectureModel, List<T>, ArchitectureModel> replace,
        Function<T, String> id) {

    public static final ElementKind<Zone> ZONES = new ElementKind<>("zones", "zone", Zone.class,
            ArchitectureModel::zones,
            (m, l) -> m.withElements(l, m.components(), m.flows(), m.dataObjects(), m.scenarios()), Zone::id);
    public static final ElementKind<Component> COMPONENTS = new ElementKind<>("components", "cmp", Component.class,
            ArchitectureModel::components,
            (m, l) -> m.withElements(m.zones(), l, m.flows(), m.dataObjects(), m.scenarios()), Component::id);
    public static final ElementKind<Flow> FLOWS = new ElementKind<>("flows", "flow", Flow.class,
            ArchitectureModel::flows,
            (m, l) -> m.withElements(m.zones(), m.components(), l, m.dataObjects(), m.scenarios()), Flow::id);
    public static final ElementKind<DataObject> DATA_OBJECTS = new ElementKind<>("data-objects", "data",
            DataObject.class, ArchitectureModel::dataObjects,
            (m, l) -> m.withElements(m.zones(), m.components(), m.flows(), l, m.scenarios()), DataObject::id);
    public static final ElementKind<Scenario> SCENARIOS = new ElementKind<>("scenarios", "scenario",
            Scenario.class, ArchitectureModel::scenarios,
            (m, l) -> m.withElements(m.zones(), m.components(), m.flows(), m.dataObjects(), l), Scenario::id);

    public static final List<ElementKind<?>> ALL = List.of(ZONES, COMPONENTS, FLOWS, DATA_OBJECTS, SCENARIOS);

    public static ElementKind<?> fromPath(String path) {
        return ALL.stream().filter(k -> k.path.equals(path)).findFirst().orElse(null);
    }
}
