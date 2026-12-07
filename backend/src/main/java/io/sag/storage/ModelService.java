package io.sag.storage;

import io.sag.analysis.ModelValidator;
import io.sag.analysis.ValidationIssue;
import io.sag.api.BadRequestException;
import io.sag.api.ConflictException;
import io.sag.api.NotFoundException;
import io.sag.layout.AutoLayout;
import io.sag.model.ArchitectureModel;
import io.sag.model.Component;
import io.sag.model.DataObject;
import io.sag.model.Flow;
import io.sag.model.Scenario;
import io.sag.model.Zone;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Opérations sur les modèles. Chaque écriture : résolution des références par nom, placement automatique des
 * éléments sans position, validation référentielle (refus en 400 si incohérent), incrément de révision, persistance.
 */
@Service
public class ModelService {
    private final ModelRepository repository;
    private final JsonMapper mapper;
    private final Clock clock;
    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    public ModelService(ModelRepository repository, JsonMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
        this.clock = Clock.systemUTC();
    }

    // ---------------------------------------------------------------- modèles

    public List<ModelSummary> list() {
        return repository.findAll().stream().map(ModelSummary::of).toList();
    }

    public ArchitectureModel get(String id) {
        return repository.find(id).orElseThrow(() -> new NotFoundException("Modèle introuvable : " + id));
    }

    /** Crée (ou importe) un modèle. L'identifiant fourni est conservé s'il est libre, sinon un nouveau est généré. */
    public ArchitectureModel create(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw new BadRequestException("Un objet JSON est attendu.");
        }
        ObjectNode node = ((ObjectNode) body).deepCopy();
        if (!node.hasNonNull("name") || node.get("name").asString().isBlank()) {
            node.put("name", "Nouveau modèle");
        }
        ensureElementIds(node);
        ArchitectureModel draft = read(node, ArchitectureModel.class);
        String requested = draft.id();
        String id = ModelRepository.isSafeId(requested) && !repository.exists(requested)
                ? requested
                : newModelId(draft.name());
        Instant now = clock.instant();
        ArchitectureModel model = draft.withIdentity(id, now, now, 0);
        synchronized (lock(id)) {
            return persist(model, now);
        }
    }

    /** Remplace intégralement un modèle. Si {@code revision} est fourni (> 0), il doit correspondre à la révision courante. */
    public ArchitectureModel replace(String id, JsonNode body) {
        if (body == null || !body.isObject()) {
            throw new BadRequestException("Un objet JSON est attendu.");
        }
        ObjectNode node = ((ObjectNode) body).deepCopy();
        ensureElementIds(node);
        ArchitectureModel incoming = read(node, ArchitectureModel.class);
        synchronized (lock(id)) {
            ArchitectureModel current = get(id);
            if (incoming.revision() > 0 && incoming.revision() != current.revision()) {
                throw new ConflictException("Le modèle a été modifié entre-temps (révision courante "
                        + current.revision() + ", reçue " + incoming.revision() + "). Rechargez-le.");
            }
            return persist(incoming.withIdentity(id, current.createdAt(), null, current.revision()), clock.instant());
        }
    }

    /** Met à jour les propriétés racine (nom, description, contexte, tags...) par fusion profonde. */
    public ArchitectureModel patch(String id, JsonNode body) {
        ObjectNode patch = requireObject(body);
        for (String forbidden : List.of("id", "zones", "components", "flows", "dataObjects", "scenarios")) {
            patch.remove(forbidden);
        }
        return update(id, current -> {
            ObjectNode node = mapper.valueToTree(current);
            merge(node, patch);
            return read(node, ArchitectureModel.class);
        });
    }

    public void delete(String id) {
        synchronized (lock(id)) {
            if (!repository.delete(id)) {
                throw new NotFoundException("Modèle introuvable : " + id);
            }
        }
    }

    public ArchitectureModel duplicate(String id, String name) {
        ArchitectureModel source = get(id);
        String newName = name == null || name.isBlank() ? source.name() + " (copie)" : name;
        ObjectNode node = mapper.valueToTree(source.withName(newName));
        node.remove("id");
        return create(node);
    }

    public ArchitectureModel layout(String id, boolean full) {
        return update(id, current -> full ? AutoLayout.layoutAll(current) : current);
    }

    // ---------------------------------------------------------------- éléments

    public <T> List<T> listElements(String modelId, ElementKind<T> kind) {
        return kind.list().apply(get(modelId));
    }

    public <T> T getElement(String modelId, ElementKind<T> kind, String elementId) {
        return find(get(modelId), kind, elementId)
                .orElseThrow(() -> new NotFoundException(kind.prefix() + " introuvable : " + elementId));
    }

    /** Crée l'élément, ou le remplace entièrement si son identifiant existe déjà. */
    public <T> T putElement(String modelId, ElementKind<T> kind, String elementId, JsonNode body, boolean merge) {
        ObjectNode node = requireObject(body);
        if (elementId != null) {
            node.put("id", elementId);
        }
        String[] resultId = new String[1];
        ArchitectureModel saved = update(modelId, current -> {
            ArchitectureModel next = upsert(current, kind, node, merge);
            resultId[0] = node.get("id").asString();
            return next;
        });
        return find(saved, kind, resultId[0]).orElseThrow();
    }

    public <T> void deleteElement(String modelId, ElementKind<T> kind, String elementId) {
        update(modelId, current -> {
            if (find(current, kind, elementId).isEmpty()) {
                throw new NotFoundException(kind.prefix() + " introuvable : " + elementId);
            }
            return remove(current, kind, elementId);
        });
    }

    /**
     * Applique un lot de créations/mises à jour (fusion avec l'existant) puis de suppressions, en une seule révision.
     * Corps : {@code {zones:[], components:[], flows:[], dataObjects:[], scenarios:[], delete:{components:[ids]...}}}.
     */
    public ArchitectureModel batch(String modelId, JsonNode body) {
        ObjectNode root = requireObject(body);
        return update(modelId, current -> {
            ArchitectureModel next = current;
            Map<String, ElementKind<?>> order = new java.util.LinkedHashMap<>();
            order.put("dataObjects", ElementKind.DATA_OBJECTS);
            order.put("zones", ElementKind.ZONES);
            order.put("components", ElementKind.COMPONENTS);
            order.put("flows", ElementKind.FLOWS);
            order.put("scenarios", ElementKind.SCENARIOS);
            for (Map.Entry<String, ElementKind<?>> entry : order.entrySet()) {
                JsonNode items = root.get(entry.getKey());
                if (items == null || items.isNull()) {
                    continue;
                }
                if (!items.isArray()) {
                    throw new BadRequestException("'" + entry.getKey() + "' doit être un tableau.");
                }
                for (JsonNode item : items) {
                    next = upsert(next, entry.getValue(), requireObject(item), true);
                }
            }
            JsonNode deletions = root.get("delete");
            if (deletions != null && deletions.isObject()) {
                for (Map.Entry<String, ElementKind<?>> entry : order.entrySet()) {
                    JsonNode ids = deletions.get(entry.getKey());
                    if (ids != null && ids.isArray()) {
                        for (JsonNode elementId : ids) {
                            next = remove(next, entry.getValue(), elementId.asString());
                        }
                    }
                }
            }
            return next;
        });
    }

    // ---------------------------------------------------------------- mécanique interne

    private ArchitectureModel update(String id, UnaryOperator<ArchitectureModel> change) {
        synchronized (lock(id)) {
            ArchitectureModel current = get(id);
            ArchitectureModel changed = change.apply(current);
            return persist(changed.withIdentity(id, current.createdAt(), null, current.revision()), clock.instant());
        }
    }

    private ArchitectureModel persist(ArchitectureModel model, Instant now) {
        ArchitectureModel resolved = AutoLayout.layoutMissing(ModelNormalizer.resolveReferences(model));
        List<ValidationIssue> issues = ModelValidator.validate(resolved);
        if (!issues.isEmpty()) {
            throw new BadRequestException("Modèle incohérent : " + issues.size() + " problème(s).", issues);
        }
        Instant created = resolved.createdAt() == null ? now : resolved.createdAt();
        ArchitectureModel saved = resolved.withIdentity(resolved.id(), created, now, resolved.revision() + 1);
        repository.save(saved);
        return saved;
    }

    private <T> ArchitectureModel upsert(ArchitectureModel model, ElementKind<T> kind, ObjectNode input, boolean merge) {
        ObjectNode node = input.deepCopy();
        if (!node.hasNonNull("id") || node.get("id").asString().isBlank()) {
            node.put("id", newElementId(model, kind, node));
            input.put("id", node.get("id").asString());
        }
        String elementId = node.get("id").asString();
        List<T> elements = new ArrayList<>(kind.list().apply(model));
        int index = indexOf(elements, kind, elementId);
        T element;
        if (index >= 0 && merge) {
            ObjectNode existing = mapper.valueToTree(elements.get(index));
            merge(existing, node);
            element = read(existing, kind.type());
        } else {
            element = read(node, kind.type());
        }
        if (index >= 0) {
            elements.set(index, element);
        } else {
            elements.add(element);
        }
        return kind.replace().apply(model, elements);
    }

    /** Suppression avec nettoyage des références (flux d'un composant, étapes de scénario, usages de données...). */
    private ArchitectureModel remove(ArchitectureModel model, ElementKind<?> kind, String elementId) {
        List<Zone> zones = model.zones();
        List<Component> components = model.components();
        List<Flow> flows = model.flows();
        List<DataObject> dataObjects = model.dataObjects();
        List<Scenario> scenarios = model.scenarios();
        if (kind == ElementKind.ZONES) {
            String parent = zones.stream().filter(z -> z.id().equals(elementId)).findFirst()
                    .map(Zone::parentId).orElse(null);
            zones = zones.stream().filter(z -> !z.id().equals(elementId))
                    .map(z -> elementId.equals(z.parentId()) ? new Zone(z.id(), z.name(), z.kind(), parent,
                            z.provider(), z.trustLevel(), z.description(), z.owner(), z.tags(), z.properties(),
                            z.color(), z.layout()) : z)
                    .toList();
            components = components.stream()
                    .map(c -> elementId.equals(c.zoneId()) ? new Component(c.id(), c.name(), c.type(),
                            c.technology(), parent, c.description(), c.owner(), c.criticality(), c.lifecycle(),
                            c.hosting(), c.dataUsages(), c.tags(), c.properties(), c.layout()) : c)
                    .toList();
        } else if (kind == ElementKind.COMPONENTS) {
            components = components.stream().filter(c -> !c.id().equals(elementId)).toList();
            Set<String> removedFlows = flows.stream()
                    .filter(f -> elementId.equals(f.sourceId()) || elementId.equals(f.targetId()))
                    .map(Flow::id)
                    .collect(Collectors.toSet());
            flows = flows.stream().filter(f -> !removedFlows.contains(f.id())).toList();
            scenarios = withoutSteps(scenarios, removedFlows);
        } else if (kind == ElementKind.FLOWS) {
            flows = flows.stream().filter(f -> !f.id().equals(elementId)).toList();
            scenarios = withoutSteps(scenarios, Set.of(elementId));
        } else if (kind == ElementKind.DATA_OBJECTS) {
            dataObjects = dataObjects.stream().filter(d -> !d.id().equals(elementId)).toList();
            flows = flows.stream()
                    .map(f -> new Flow(f.id(), f.name(), f.sourceId(), f.targetId(), f.description(), f.protocol(),
                            f.interaction(), f.bidirectional(), f.scope(),
                            f.dataObjectIds().stream().filter(d -> !d.equals(elementId)).toList(), f.encryption(),
                            f.authentication(), f.channel(), f.frequency(), f.volume(), f.lifecycle(), f.tags(),
                            f.properties(), f.layout()))
                    .toList();
            components = components.stream()
                    .map(c -> new Component(c.id(), c.name(), c.type(), c.technology(), c.zoneId(), c.description(),
                            c.owner(), c.criticality(), c.lifecycle(), c.hosting(),
                            c.dataUsages().stream().filter(u -> !elementId.equals(u.dataObjectId())).toList(),
                            c.tags(), c.properties(), c.layout()))
                    .toList();
        } else if (kind == ElementKind.SCENARIOS) {
            scenarios = scenarios.stream().filter(s -> !s.id().equals(elementId)).toList();
        }
        return model.withElements(zones, components, flows, dataObjects, scenarios);
    }

    private static List<Scenario> withoutSteps(List<Scenario> scenarios, Set<String> flowIds) {
        return scenarios.stream()
                .map(s -> new Scenario(s.id(), s.name(), s.description(),
                        s.steps().stream().filter(st -> !flowIds.contains(st.flowId())).toList()))
                .toList();
    }

    private <T> java.util.Optional<T> find(ArchitectureModel model, ElementKind<T> kind, String elementId) {
        return kind.list().apply(model).stream()
                .filter(e -> Objects.equals(kind.id().apply(e), elementId))
                .findFirst();
    }

    private static <T> int indexOf(List<T> elements, ElementKind<T> kind, String elementId) {
        for (int i = 0; i < elements.size(); i++) {
            if (Objects.equals(kind.id().apply(elements.get(i)), elementId)) {
                return i;
            }
        }
        return -1;
    }

    private String newElementId(ArchitectureModel model, ElementKind<?> kind, ObjectNode node) {
        Set<String> existing = allIds(model);
        String name = node.path("name").asString("");
        if (name.isBlank() && kind == ElementKind.FLOWS) {
            name = node.path("sourceId").asString("") + "-to-" + node.path("targetId").asString("");
        }
        return Ids.unique(kind.prefix(), name, existing);
    }

    private static Set<String> allIds(ArchitectureModel model) {
        Set<String> ids = new HashSet<>();
        for (ElementKind<?> kind : ElementKind.ALL) {
            collectIds(model, kind, ids);
        }
        return ids;
    }

    private static <T> void collectIds(ArchitectureModel model, ElementKind<T> kind, Set<String> ids) {
        kind.list().apply(model).forEach(e -> ids.add(kind.id().apply(e)));
    }

    /** Attribue un identifiant aux éléments d'un modèle complet (création/import/remplacement) qui n'en ont pas. */
    private void ensureElementIds(ObjectNode model) {
        Set<String> used = new HashSet<>();
        Map<String, String> prefixes = Map.of("zones", "zone", "components", "cmp", "flows", "flow", "dataObjects",
                "data", "scenarios", "scenario");
        for (String collection : prefixes.keySet()) {
            JsonNode items = model.get(collection);
            if (items != null && items.isArray()) {
                items.forEach(item -> {
                    if (item.hasNonNull("id")) {
                        used.add(item.get("id").asString());
                    }
                });
            }
        }
        for (Map.Entry<String, String> entry : prefixes.entrySet()) {
            JsonNode items = model.get(entry.getKey());
            if (items == null || !items.isArray()) {
                continue;
            }
            for (JsonNode item : items) {
                if (item.isObject() && (!item.hasNonNull("id") || item.get("id").asString().isBlank())) {
                    String name = item.path("name").asString("");
                    if (name.isBlank()) {
                        name = item.path("sourceId").asString("") + "-to-" + item.path("targetId").asString("");
                    }
                    String id = Ids.unique(entry.getValue(), name, used);
                    used.add(id);
                    ((ObjectNode) item).put("id", id);
                }
            }
        }
    }

    private String newModelId(String name) {
        String base = Ids.slug(name);
        base = base.isEmpty() ? "model" : base;
        String candidate = base;
        while (repository.exists(candidate)) {
            candidate = base + "-" + Ids.randomSuffix(4);
        }
        return candidate;
    }

    /** Fusion profonde : les objets sont fusionnés récursivement, les autres valeurs (dont tableaux) remplacées. */
    static void merge(ObjectNode target, JsonNode patch) {
        for (Map.Entry<String, JsonNode> entry : patch.properties()) {
            JsonNode existing = target.get(entry.getKey());
            if (existing != null && existing.isObject() && entry.getValue().isObject()) {
                merge((ObjectNode) existing, entry.getValue());
            } else {
                target.set(entry.getKey(), entry.getValue());
            }
        }
    }

    private <T> T read(JsonNode node, Class<T> type) {
        try {
            return mapper.treeToValue(node, type);
        } catch (JacksonException e) {
            throw new BadRequestException("JSON invalide pour " + type.getSimpleName() + " : " + e.getOriginalMessage()
                    + " (valeurs autorisées : GET /api/catalog)");
        }
    }

    private static ObjectNode requireObject(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw new BadRequestException("Un objet JSON est attendu.");
        }
        return ((ObjectNode) body).deepCopy();
    }

    private Object lock(String id) {
        return locks.computeIfAbsent(id, k -> new Object());
    }

    /** Utilisé par l'amorçage : enregistre un modèle tel quel (identifiant compris). */
    public ArchitectureModel importAs(String id, ArchitectureModel model) {
        Instant now = clock.instant();
        synchronized (lock(id)) {
            return persist(model.withIdentity(id, now, now, 0), now);
        }
    }

    public boolean isEmpty() {
        return repository.findAll().isEmpty();
    }
}
