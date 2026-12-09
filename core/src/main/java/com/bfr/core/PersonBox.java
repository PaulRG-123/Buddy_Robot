package com.bfr.core;

/**
 * Représente UNE personne détectée dans une image.
 * Les coordonnées sont en pixels, dans le repère de l'image d'origine
 * (0,0 = coin en haut à gauche).
 */
public class PersonBox {
    public final float x1, y1; // coin supérieur gauche
    public final float x2, y2; // coin inférieur droit
    public final float confidence; // confiance du modèle, entre 0 et 1

    public PersonBox(float x1, float y1, float x2, float y2, float confidence) {
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
        this.confidence = confidence;
    }

    /** Abscisse du centre de la boîte : utile plus tard pour que Buddy tourne la tête. */
    public float centerX() { return (x1 + x2) / 2f; }

    /** Ordonnée du centre de la boîte. */
    public float centerY() { return (y1 + y2) / 2f; }

    public float width()  { return x2 - x1; }
    public float height() { return y2 - y1; }
}