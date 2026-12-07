package io.sag.storage;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;

/** Génération d'identifiants lisibles (slug du nom), utiles pour les exports et pour les agents qui les réutilisent. */
public final class Ids {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";

    private Ids() {}

    public static String slug(String value) {
        if (value == null) {
            return "";
        }
        String ascii = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        return slug.length() > 60 ? slug.substring(0, 60).replaceAll("-+$", "") : slug;
    }

    public static String randomSuffix(int length) {
        StringBuilder builder = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            builder.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return builder.toString();
    }

    /** Identifiant dérivé du nom, unique parmi {@code existing}. */
    public static String unique(String prefix, String name, Collection<String> existing) {
        String base = slug(name);
        base = base.isEmpty() ? prefix + "-" + randomSuffix(6) : base;
        String candidate = base;
        int counter = 2;
        while (existing.contains(candidate)) {
            candidate = base + "-" + counter++;
        }
        return candidate;
    }
}
