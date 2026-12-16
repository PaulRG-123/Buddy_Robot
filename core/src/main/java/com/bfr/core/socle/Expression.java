package com.bfr.core.socle;

import java.util.Locale;

/**
 * Les six attitudes obligatoires (cahier des charges §24, « Chorégraphie des réactions »).
 * L'adaptateur Android les traduit en expressions Buddy, par exemple :
 * DISPONIBLE -> NEUTRAL, ATTENTIF -> LISTENING, REFLEXION -> THINKING,
 * EXPLICATION -> HAPPY, SATISFACTION -> HAPPY + SMILE, DIFFICULTE -> SAD.
 * Ce choix reste à valider sur le robot (UX-01).
 */
public enum Expression {
    DISPONIBLE, ATTENTIF, REFLEXION, EXPLICATION, SATISFACTION, DIFFICULTE;

    /** Expression correspondant au texte (casse ignorée), ou null si elle n'est pas au catalogue. */
    public static Expression depuis(String texte) {
        if (texte == null) {
            return null;
        }
        String nom = texte.trim().toUpperCase(Locale.ROOT);
        for (Expression e : values()) {
            if (e.name().equals(nom)) {
                return e;
            }
        }
        return null;
    }
}
