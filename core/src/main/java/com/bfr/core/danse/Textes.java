package com.bfr.core.danse;

import java.text.Normalizer;
import java.util.Locale;

/** Outils de texte pour comparer des phrases reconnues : minuscules, sans accents ni ponctuation. */
final class Textes {

    private Textes() {
    }

    /** "TARS, danse sur Daft-Punk !" -> "tars danse sur daft punk" */
    static String normaliser(String texte) {
        if (texte == null) {
            return "";
        }
        String sansAccents = Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    /** Vrai si l'expression (un ou plusieurs mots, déjà normalisée) apparaît en mots entiers dans la phrase normalisée. */
    static boolean contient(String phraseNormalisee, String expressionNormalisee) {
        if (expressionNormalisee.isEmpty()) {
            return false;
        }
        return (" " + phraseNormalisee + " ").contains(" " + expressionNormalisee + " ");
    }
}
