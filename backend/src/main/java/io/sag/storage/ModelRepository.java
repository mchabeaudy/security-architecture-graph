package io.sag.storage;

import io.sag.api.BadRequestException;
import io.sag.model.ArchitectureModel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stockage fichier : {@code <dir>/models/<id>.json} (un modèle par fichier, lisible et versionnable) et
 * {@code <dir>/snapshots/<id>.<ext>} (dernier rendu graphique exporté par l'éditeur).
 */
@Repository
public class ModelRepository {
    private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]{0,99}$");

    private final Path modelsDir;
    private final Path snapshotsDir;
    private final JsonMapper mapper;

    public ModelRepository(@Value("${sag.storage.dir}") String dir, JsonMapper mapper) {
        Path root = Path.of(dir).toAbsolutePath().normalize();
        this.modelsDir = root.resolve("models");
        this.snapshotsDir = root.resolve("snapshots");
        this.mapper = mapper;
        try {
            Files.createDirectories(modelsDir);
            Files.createDirectories(snapshotsDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de créer le répertoire de stockage " + root, e);
        }
    }

    public static boolean isSafeId(String id) {
        return id != null && SAFE_ID.matcher(id).matches();
    }

    public List<ArchitectureModel> findAll() {
        List<ArchitectureModel> models = new ArrayList<>();
        try (Stream<Path> files = Files.list(modelsDir)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                try {
                    models.add(mapper.readValue(file.toFile(), ArchitectureModel.class));
                } catch (RuntimeException e) {
                    // Fichier corrompu ou édité à la main de façon invalide : ignoré dans la liste.
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        models.sort(Comparator.comparing(ArchitectureModel::updatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return models;
    }

    public Optional<ArchitectureModel> find(String id) {
        Path file = modelFile(id);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        return Optional.of(mapper.readValue(file.toFile(), ArchitectureModel.class));
    }

    public boolean exists(String id) {
        return isSafeId(id) && Files.exists(modelFile(id));
    }

    public void save(ArchitectureModel model) {
        Path file = modelFile(model.id());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            mapper.writerWithDefaultPrettyPrinter().writeValue(temp.toFile(), model);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public boolean delete(String id) {
        try {
            Files.deleteIfExists(snapshotFile(id, "png"));
            Files.deleteIfExists(snapshotFile(id, "svg"));
            return Files.deleteIfExists(modelFile(id));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void saveSnapshot(String id, String extension, byte[] content) {
        try {
            Files.write(snapshotFile(id, extension), content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Optional<byte[]> findSnapshot(String id, String extension) {
        Path file = snapshotFile(id, extension);
        try {
            return Files.exists(file) ? Optional.of(Files.readAllBytes(file)) : Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path modelFile(String id) {
        return modelsDir.resolve(checked(id) + ".json");
    }

    private Path snapshotFile(String id, String extension) {
        if (!"png".equals(extension) && !"svg".equals(extension)) {
            throw new BadRequestException("Format d'image non supporté : " + extension);
        }
        return snapshotsDir.resolve(checked(id) + "." + extension);
    }

    private static String checked(String id) {
        if (!isSafeId(id)) {
            throw new BadRequestException("Identifiant de modèle invalide : " + id);
        }
        return id;
    }
}
