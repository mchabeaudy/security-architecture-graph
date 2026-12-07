package io.sag.analysis;

/** Incohérence structurelle d'un modèle (identifiant manquant, référence inconnue...). */
public record ValidationIssue(String elementId, String field, String message) {}
