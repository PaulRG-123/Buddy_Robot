package com.bfr.core.danse;

import java.util.ArrayList;
import java.util.List;

/**
 * Fabrique une danse SANS ROUES calée sur le tempo :
 * <ul>
 *   <li>tête « oui » : petit hochement à chaque temps ;</li>
 *   <li>tête « non » : balancement gauche/droite tous les deux temps ;</li>
 *   <li>LEDs : nouvelle couleur à chaque mesure de 4 temps ;</li>
 *   <li>visage : une animation toutes les deux mesures.</li>
 * </ul>
 * Les angles et vitesses restent dans les limites documentées du SDK 2.4
 * (oui : -35° à 45°, 49,2°/s ; non : -90° à 90°, 140°/s).
 * Le tempo vient du catalogue : il ne peut pas être mesuré sur le son, que le lecteur YouTube ne donne pas.
 */
public final class Choregraphie {

    public static final int BPM_MIN = 60;
    public static final int BPM_MAX = 160;

    public static final float OUI_MIN = -35f;
    public static final float OUI_MAX = 45f;
    public static final float OUI_VITESSE_MAX = 49f;
    public static final float NON_MIN = -90f;
    public static final float NON_MAX = 90f;
    public static final float NON_VITESSE_MAX = 140f;

    static final float AMPLITUDE_OUI = 12f;
    static final float AMPLITUDE_NON = 25f;
    private static final float VITESSE_MIN = 5f;

    private static final String[] COULEURS = {"#FF0055", "#00C8FF", "#FFD000", "#7CFF00"};
    private static final String[] ANIMATIONS = {"SMILE", "BLINK_EYES", "TEASE", "WHISTLE"};

    private Choregraphie() {
    }

    /** Durée d'un temps en millisecondes, tempo borné entre 60 et 160 bpm. */
    public static long dureeTempsMs(int bpm) {
        int b = Math.max(BPM_MIN, Math.min(BPM_MAX, bpm));
        return 60_000L / b;
    }

    public static List<PasDeDanse> generer(int bpm, long dureeMs) {
        long temps = dureeTempsMs(bpm);
        float vitesseOui = vitesse(AMPLITUDE_OUI, temps, OUI_VITESSE_MAX);
        float vitesseNon = vitesse(2 * AMPLITUDE_NON, 2 * temps, NON_VITESSE_MAX);

        List<PasDeDanse> pas = new ArrayList<>();
        int i = 0;
        for (long t = 0; t < dureeMs; t += temps, i++) {
            pas.add(PasDeDanse.hocher(t, (i % 2 == 0) ? AMPLITUDE_OUI : 0f, vitesseOui));
            if (i % 2 == 0) {
                float cote = ((i / 2) % 2 == 0) ? AMPLITUDE_NON : -AMPLITUDE_NON;
                pas.add(PasDeDanse.tourner(t, cote, vitesseNon));
            }
            if (i % 4 == 0) {
                pas.add(PasDeDanse.leds(t, COULEURS[(i / 4) % COULEURS.length]));
            }
            if (i % 8 == 4) {
                pas.add(PasDeDanse.visage(t, ANIMATIONS[(i / 8) % ANIMATIONS.length]));
            }
        }
        return pas;
    }

    /** Vitesse pour finir le geste dans le temps imparti, avec une marge, bornée par le maximum du moteur. */
    static float vitesse(float deplacementDeg, long dureeMs, float max) {
        float v = deplacementDeg / (dureeMs / 1000f) * 1.5f;
        return Math.min(max, Math.max(VITESSE_MIN, v));
    }
}
