package com.bfr.core.gesture;

/**
 * Les familles de gestes qui nous intéressent.
 * Le modèle peut connaître 18 gestes, mais Buddy n'en utilise que deux :
 * on regroupe donc tout le reste dans OTHER.
 */
public enum GestureType {
    PALM,        // main ouverte (sert pour "stop" et pour "bonjour")
    ONE_FINGER,  // index levé (sert pour "suis-moi")
    OTHER;       // tout autre geste : ignoré

    /**
     * Fait le lien entre le nom de classe du modèle et notre type.
     * C'est LE seul endroit à modifier si votre modèle utilise d'autres noms.
     */
    public static GestureType fromLabel(String label) {
        switch (label) {
            case "palm":
            case "stop":
                return PALM;
            case "one":
                return ONE_FINGER;
            default:
                return OTHER;
        }
    }
}