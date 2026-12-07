package io.sag.api;

import io.sag.storage.ElementKind;
import io.sag.storage.ModelService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Opérations unitaires sur les éléments d'un modèle :
 * {@code /api/models/{id}/{zones|components|flows|data-objects|scenarios}[/{elementId}]}.
 */
@RestController
@RequestMapping("/api/models/{modelId}/{kind:zones|components|flows|data-objects|scenarios}")
public class ElementController {
    private final ModelService service;

    public ElementController(ModelService service) {
        this.service = service;
    }

    @GetMapping
    List<?> list(@PathVariable String modelId, @PathVariable String kind) {
        return service.listElements(modelId, kind(kind));
    }

    @GetMapping("/{elementId}")
    Object get(@PathVariable String modelId, @PathVariable String kind, @PathVariable String elementId) {
        return service.getElement(modelId, kind(kind), elementId);
    }

    /** Crée l'élément (identifiant généré depuis le nom s'il est absent) ou le remplace si l'identifiant existe. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Object create(@PathVariable String modelId, @PathVariable String kind, @RequestBody JsonNode body) {
        return service.putElement(modelId, kind(kind), null, body, false);
    }

    @PutMapping("/{elementId}")
    Object replace(@PathVariable String modelId, @PathVariable String kind, @PathVariable String elementId,
            @RequestBody JsonNode body) {
        return service.putElement(modelId, kind(kind), elementId, body, false);
    }

    /** Fusion : seuls les champs fournis sont modifiés (les objets imbriqués sont fusionnés, les tableaux remplacés). */
    @PatchMapping("/{elementId}")
    Object patch(@PathVariable String modelId, @PathVariable String kind, @PathVariable String elementId,
            @RequestBody JsonNode body) {
        service.getElement(modelId, kind(kind), elementId);
        return service.putElement(modelId, kind(kind), elementId, body, true);
    }

    @DeleteMapping("/{elementId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String modelId, @PathVariable String kind, @PathVariable String elementId) {
        service.deleteElement(modelId, kind(kind), elementId);
    }

    private static ElementKind<?> kind(String path) {
        ElementKind<?> kind = ElementKind.fromPath(path);
        if (kind == null) {
            throw new NotFoundException("Collection inconnue : " + path);
        }
        return kind;
    }
}
