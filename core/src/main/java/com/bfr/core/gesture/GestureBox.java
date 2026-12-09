package com.bfr.core.gesture;

/** Une main détectée dans l'image, avec le geste reconnu (même logique que PersonBox). */
public class GestureBox {
    public final float x1, y1; // coin supérieur gauche
    public final float x2, y2; // coin inférieur droit
    public final float confidence; // confiance du modèle, entre 0 et 1
    public final String label;     // nom de classe brut donné par le modèle ("palm", "one"...)
    public final GestureType type; // notre regroupement (PALM, ONE_FINGER, OTHER)

    public GestureBox(float x1, float y1, float x2, float y2, float confidence, String label) {
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
        this.confidence = confidence;
        this.label = label;
        this.type = GestureType.fromLabel(label);
    }

    /** Abscisse du centre de la main : sert à repérer le mouvement de "bonjour". */
    public float centerX() { return (x1 + x2) / 2f; }

    public float width()  { return x2 - x1; }
    public float height() { return y2 - y1; }
}