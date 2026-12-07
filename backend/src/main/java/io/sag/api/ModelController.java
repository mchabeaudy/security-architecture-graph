package io.sag.api;

import io.sag.analysis.ModelAnalysis;
import io.sag.analysis.ModelAnalyzer;
import io.sag.analysis.ModelValidator;
import io.sag.analysis.ValidationIssue;
import io.sag.model.ArchitectureModel;
import io.sag.storage.ModelService;
import io.sag.storage.ModelSummary;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/models")
public class ModelController {
    private final ModelService service;

    public ModelController(ModelService service) {
        this.service = service;
    }

    @GetMapping
    List<ModelSummary> list() {
        return service.list();
    }

    /** Crée un modèle (corps minimal {@code {"name": "..."}}) ou importe un modèle complet. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ArchitectureModel create(@RequestBody JsonNode body) {
        return service.create(body);
    }

    @GetMapping("/{id}")
    ArchitectureModel get(@PathVariable String id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    ArchitectureModel replace(@PathVariable String id, @RequestBody JsonNode body) {
        return service.replace(id, body);
    }

    @PatchMapping("/{id}")
    ArchitectureModel patch(@PathVariable String id, @RequestBody JsonNode body) {
        return service.patch(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id) {
        service.delete(id);
    }

    @PostMapping("/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    ArchitectureModel duplicate(@PathVariable String id, @RequestBody(required = false) Map<String, String> body) {
        return service.duplicate(id, body == null ? null : body.get("name"));
    }

    /** Révision courante : permet à l'éditeur de détecter les modifications faites par un autre client (agent). */
    @GetMapping("/{id}/revision")
    Map<String, Object> revision(@PathVariable String id) {
        ArchitectureModel model = service.get(id);
        Instant updated = model.updatedAt();
        return Map.of("id", id, "revision", model.revision(), "updatedAt", updated == null ? "" : updated.toString());
    }

    @PostMapping("/{id}/batch")
    ArchitectureModel batch(@PathVariable String id, @RequestBody JsonNode body) {
        return service.batch(id, body);
    }

    /** {@code mode=missing} (défaut) place les éléments sans position ; {@code mode=full} recalcule tout. */
    @PostMapping("/{id}/layout")
    ArchitectureModel layout(@PathVariable String id, @RequestParam(defaultValue = "missing") String mode) {
        return service.layout(id, "full".equalsIgnoreCase(mode));
    }

    @GetMapping("/{id}/validation")
    List<ValidationIssue> validation(@PathVariable String id) {
        return ModelValidator.validate(service.get(id));
    }

    @GetMapping("/{id}/analysis")
    ModelAnalysis analysis(@PathVariable String id) {
        return ModelAnalyzer.analyze(service.get(id));
    }
}
