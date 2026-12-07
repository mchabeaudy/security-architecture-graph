package io.sag.model;

/** Position (coordonnées absolues du canevas) et taille optionnelle d'un élément. */
public record Bounds(double x, double y, Double width, Double height) {
    public static Bounds at(double x, double y) {
        return new Bounds(x, y, null, null);
    }

    public static Bounds of(double x, double y, double width, double height) {
        return new Bounds(x, y, width, height);
    }
}
