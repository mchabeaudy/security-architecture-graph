package io.sag.model;

/** Énumération documentée : chaque valeur porte un libellé et une description exploitables par un outil documentaire. */
public interface Labelled {
    String name();

    String label();

    String description();
}
