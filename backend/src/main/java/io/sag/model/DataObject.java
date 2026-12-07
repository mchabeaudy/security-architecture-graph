package io.sag.model;

import java.util.List;
import java.util.Map;

/** Objet de données transverse (entité métier, document, événement...) circulant entre composants. */
public record DataObject(
        String id,
        String name,
        String description,
        DataCategory category,
        Classification classification,
        String owner,
        String format,
        String retention,
        List<String> regulations,
        List<String> tags,
        Map<String, String> properties,
        String color) {
    public DataObject {
        regulations = Defaults.list(regulations);
        tags = Defaults.list(tags);
        properties = Defaults.map(properties);
    }
}
