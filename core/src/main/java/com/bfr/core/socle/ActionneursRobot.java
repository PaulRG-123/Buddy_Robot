package com.bfr.core.socle;

import com.bfr.core.Robot;

/**
 * Ce que le socle demande au robot. Étend l'interface Robot existante (say, turnBody) sans la modifier.
 * Le socle n'appelle jamais turnBody : un mouvement des roues passe par une mission mobile
 * autorisée par l'opérateur (Superviseur.armer).
 * Deux implémentations : RobotSimule (PC, tests) et, côté app, un adaptateur qui appelle le SDK Buddy.
 * Toute méthode peut lever une RuntimeException : le socle la transforme en échec ou en défaut.
 */
public interface ActionneursRobot extends Robot {

    void exprimer(Expression expression);

    void regarder(Cible cible);

    /** Coupe immédiatement la parole en cours. */
    void couperParole();

    /** Arrêt immédiat des moteurs (roues et tête). Doit aussi arrêter une tâche Companion déjà lancée (MOB 07). */
    void arreterMoteurs();
}
