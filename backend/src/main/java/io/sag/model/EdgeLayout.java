package io.sag.model;

/** Ancrages graphiques d'un flux (poignées de sortie/entrée sur les composants : top, right, bottom, left). */
public record EdgeLayout(String sourceHandle, String targetHandle) {}
