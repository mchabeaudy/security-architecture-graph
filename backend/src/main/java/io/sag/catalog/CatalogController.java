package io.sag.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Points d'entrée de découverte : index de l'API, guide pour agents, vocabulaire. */
@RestController
@RequestMapping("/api")
public class CatalogController {

    @GetMapping
    Map<String, Object> index() {
        Map<String, Object> index = new LinkedHashMap<>();
        index.put("name", "security-architecture-graph");
        index.put("guide", "GET /api/guide (Markdown) : mode d'emploi complet de l'API, à lire en premier");
        index.put("endpoints", List.of(
                "GET    /api/catalog",
                "GET    /api/models",
                "POST   /api/models",
                "GET    /api/models/{id}",
                "PUT    /api/models/{id}",
                "PATCH  /api/models/{id}",
                "DELETE /api/models/{id}",
                "POST   /api/models/{id}/duplicate",
                "GET    /api/models/{id}/revision",
                "POST   /api/models/{id}/batch",
                "POST   /api/models/{id}/layout?mode=missing|full",
                "GET    /api/models/{id}/validation",
                "GET    /api/models/{id}/analysis",
                "GET    /api/models/{id}/export/{json|bundle|markdown|mermaid|plantuml|dot|zip}",
                "POST   /api/models/{id}/snapshot",
                "GET    /api/models/{id}/snapshot.png",
                "GET|POST            /api/models/{id}/{zones|components|flows|data-objects|scenarios}",
                "GET|PUT|PATCH|DELETE /api/models/{id}/{zones|components|flows|data-objects|scenarios}/{elementId}"));
        return index;
    }

    @GetMapping("/catalog")
    Map<String, Object> catalog() {
        return Catalog.build();
    }

    @GetMapping("/guide")
    ResponseEntity<String> guide() {
        try (InputStream in = new ClassPathResource("agent-guide.md").getInputStream()) {
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("text/markdown;charset=UTF-8"))
                    .body(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
