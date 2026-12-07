package io.sag.api;

import io.sag.export.DocumentBundleExporter;
import io.sag.export.DotExporter;
import io.sag.export.MarkdownExporter;
import io.sag.export.MermaidExporter;
import io.sag.export.PlantUmlExporter;
import io.sag.model.ArchitectureModel;
import io.sag.storage.ModelRepository;
import io.sag.storage.ModelService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/** Exports d'un modèle et rendu graphique (snapshot) déposé par l'éditeur. */
@RestController
@RequestMapping("/api/models/{id}")
public class ExportController {
    private static final MediaType MARKDOWN = MediaType.parseMediaType("text/markdown;charset=UTF-8");
    private static final MediaType TEXT = MediaType.parseMediaType("text/plain;charset=UTF-8");

    private final ModelService service;
    private final ModelRepository repository;
    private final JsonMapper mapper;

    public ExportController(ModelService service, ModelRepository repository, JsonMapper mapper) {
        this.service = service;
        this.repository = repository;
        this.mapper = mapper;
    }

    /** Formats : json, bundle, markdown, mermaid, plantuml, dot, zip. {@code download=true} force le téléchargement. */
    @GetMapping("/export/{format}")
    ResponseEntity<byte[]> export(@PathVariable String id, @PathVariable String format,
            @RequestParam(defaultValue = "false") boolean download) {
        ArchitectureModel model = service.get(id);
        boolean snapshot = repository.findSnapshot(id, "png").isPresent();
        return switch (format) {
            case "json" -> respond(json(model), MediaType.APPLICATION_JSON, id + ".json", download);
            case "bundle" -> respond(json(DocumentBundleExporter.export(model, snapshot)), MediaType.APPLICATION_JSON,
                    id + ".bundle.json", download);
            case "markdown", "md" -> respond(utf8(MarkdownExporter.export(model, snapshot)), MARKDOWN, id + ".md",
                    download);
            case "mermaid", "mmd" -> respond(utf8(MermaidExporter.export(model)), TEXT, id + ".mmd", download);
            case "plantuml", "puml" -> respond(utf8(PlantUmlExporter.export(model)), TEXT, id + ".puml", download);
            case "dot" -> respond(utf8(DotExporter.export(model)), TEXT, id + ".dot", download);
            case "zip" -> respond(zip(model, snapshot), MediaType.parseMediaType("application/zip"), id + ".zip", true);
            default -> throw new BadRequestException(
                    "Format inconnu : " + format + " (json, bundle, markdown, mermaid, plantuml, dot, zip)");
        };
    }

    /** Dépôt du rendu du diagramme : {@code {"png": "data:image/png;base64,...", "svg": "<svg..."}}. */
    @PostMapping("/snapshot")
    Map<String, Object> saveSnapshot(@PathVariable String id, @RequestBody Map<String, String> body) {
        service.get(id);
        String png = body.get("png");
        if (png != null) {
            String base64 = png.contains(",") ? png.substring(png.indexOf(',') + 1) : png;
            try {
                repository.saveSnapshot(id, "png", Base64.getDecoder().decode(base64));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("PNG base64 invalide.");
            }
        }
        String svg = body.get("svg");
        if (svg != null) {
            repository.saveSnapshot(id, "svg", utf8(svg));
        }
        return Map.of("png", png != null, "svg", svg != null);
    }

    @GetMapping("/snapshot.{ext:png|svg}")
    ResponseEntity<byte[]> snapshot(@PathVariable String id, @PathVariable String ext) {
        byte[] content = repository.findSnapshot(id, ext)
                .orElseThrow(() -> new NotFoundException("Aucun rendu " + ext + " pour " + id
                        + " (ouvrez le modèle dans l'éditeur puis « Enregistrer l'image »)."));
        return ResponseEntity.ok()
                .contentType("png".equals(ext) ? MediaType.IMAGE_PNG : MediaType.parseMediaType("image/svg+xml"))
                .body(content);
    }

    private byte[] zip(ArchitectureModel model, boolean snapshot) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            entry(zip, "model.json", json(model));
            entry(zip, "document-bundle.json", json(DocumentBundleExporter.export(model, snapshot)));
            entry(zip, "architecture.md", utf8(MarkdownExporter.export(model, snapshot)));
            entry(zip, "diagram.mmd", utf8(MermaidExporter.export(model)));
            entry(zip, "diagram.puml", utf8(PlantUmlExporter.export(model)));
            entry(zip, "diagram.dot", utf8(DotExporter.export(model)));
            repository.findSnapshot(model.id(), "png").ifPresent(png -> entry(zip, "diagram.png", png));
            repository.findSnapshot(model.id(), "svg").ifPresent(svg -> entry(zip, "diagram.svg", svg));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static void entry(ZipOutputStream zip, String name, byte[] content) {
        try {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(content);
            zip.closeEntry();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private byte[] json(Object value) {
        return mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(value);
    }

    private static byte[] utf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static ResponseEntity<byte[]> respond(byte[] body, MediaType type, String filename, boolean download) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok().contentType(type);
        if (download) {
            builder.header(HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment().filename(filename).build().toString());
        }
        return builder.body(body);
    }
}
