package com.bfr.core.socle;

import java.util.Locale;

/** Directions de regard autorisées pour look_at_target. La cible visuelle réelle viendra du lot vision (LT-04). */
public enum Cible {
    CENTRE, GAUCHE, DROITE, HAUT, BAS;

    /** Cible correspondant au texte (casse ignorée), ou null si elle n'est pas au catalogue. */
    public static Cible depuis(String texte) {
        if (texte == null) {
            return null;
        }
        String nom = texte.trim().toUpperCase(Locale.ROOT);
        for (Cible c : values()) {
            if (c.name().equals(nom)) {
                return c;
            }
        }
        return null;
    }
}
