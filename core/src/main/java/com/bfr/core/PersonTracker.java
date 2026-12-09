package com.bfr.core;

import com.bfr.core.Robot;
import java.util.List;

/**
 * Décide comment tourner la tête pour garder une personne au centre de l'image.
 * Aucune dépendance au SDK Buddy : on parle uniquement à l'interface Robot,
 * donc ce code fonctionne à l'identique sur PC et sur le robot.
 */
public class PersonTracker {

    // Champ de vision horizontal de la caméra en degrés.
    // VALEUR PROVISOIRE : à remplacer par celle de la caméra de Buddy.
    private static final float HORIZONTAL_FOV_DEG = 60f;

    // Zone morte : si la personne est à moins de 10 % du centre, on ne bouge pas.
    // Évite que la tête "tremble" en permanence pour des écarts minuscules.
    private static final float DEAD_ZONE = 0.10f;

    // Gain (0 à 1) : on ne corrige qu'une partie de l'erreur à chaque image.
    // Plus c'est petit, plus le mouvement est doux (et lent).
    private static final float GAIN = 0.5f;

    private final Robot robot;

    public PersonTracker(Robot robot) {
        this.robot = robot;
    }

    /**
     * À appeler à chaque image analysée.
     * @param persons    personnes détectées sur l'image
     * @param frameWidth largeur de l'image en pixels
     */
    public void update(List<PersonBox> persons, int frameWidth) {
        if (persons.isEmpty()) return; // personne : on ne bouge pas (pour l'instant)

        // On suit la personne la plus confiante.
        // La liste est triée par confiance décroissante (grâce au NMS), donc get(0).
        PersonBox target = persons.get(0);

        // Erreur normalisée entre -1 (bord gauche) et +1 (bord droit), 0 = centre
        float halfWidth = frameWidth / 2f;
        float error = (target.centerX() - halfWidth) / halfWidth;

        if (Math.abs(error) < DEAD_ZONE) return; // déjà assez centrée

        // Conversion de l'erreur en angle : bord de l'image = moitié du champ de vision
        float angle = error * (HORIZONTAL_FOV_DEG / 2f) * GAIN;
        robot.turnBody(angle);
    }
}