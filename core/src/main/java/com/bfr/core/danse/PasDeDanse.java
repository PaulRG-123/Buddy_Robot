package com.bfr.core.danse;

/** Un geste daté de la chorégraphie, en millisecondes depuis le début de la musique. */
public final class PasDeDanse {

    public enum Type {
        /** Tête sur l'axe « oui » (haut/bas). */
        HOCHER,
        /** Tête sur l'axe « non » (gauche/droite). */
        TOURNER,
        /** Couleur de toutes les LEDs. */
        LEDS,
        /** Animation du visage (nom d'un FacialEvent Buddy). */
        VISAGE
    }

    private final long instantMs;
    private final Type type;
    private final float angle;
    private final float vitesse;
    private final String texte;

    private PasDeDanse(long instantMs, Type type, float angle, float vitesse, String texte) {
        this.instantMs = instantMs;
        this.type = type;
        this.angle = angle;
        this.vitesse = vitesse;
        this.texte = texte;
    }

    static PasDeDanse hocher(long instantMs, float angle, float vitesse) {
        return new PasDeDanse(instantMs, Type.HOCHER, angle, vitesse, null);
    }

    static PasDeDanse tourner(long instantMs, float angle, float vitesse) {
        return new PasDeDanse(instantMs, Type.TOURNER, angle, vitesse, null);
    }

    static PasDeDanse leds(long instantMs, String couleur) {
        return new PasDeDanse(instantMs, Type.LEDS, 0f, 0f, couleur);
    }

    static PasDeDanse visage(long instantMs, String evenement) {
        return new PasDeDanse(instantMs, Type.VISAGE, 0f, 0f, evenement);
    }

    public long instantMs() { return instantMs; }
    public Type type() { return type; }
    /** Angle cible en degrés (HOCHER, TOURNER). */
    public float angle() { return angle; }
    /** Vitesse en degrés par seconde (HOCHER, TOURNER). */
    public float vitesse() { return vitesse; }
    /** Couleur "#RRGGBB" (LEDS) ou nom d'animation (VISAGE). */
    public String texte() { return texte; }

    @Override
    public String toString() {
        return instantMs + "ms " + type + (texte != null ? " " + texte : " " + angle + "° à " + vitesse + "°/s");
    }
}
