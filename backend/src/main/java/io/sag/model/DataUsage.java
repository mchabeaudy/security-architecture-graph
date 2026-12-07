package io.sag.model;

/** Usage d'un objet de données par un composant (référentiel, copie, traitement, consommation...). */
public record DataUsage(String dataObjectId, DataRole role, String description) {}
