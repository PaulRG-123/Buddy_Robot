package com.bfr.core.danse;

/**
 * Ce que la danse demande au robot. Volontairement AUCUNE méthode pour les roues :
 * la danse reste stationnaire et peut donc tourner sans armement opérateur.
 * Toute méthode peut lever une RuntimeException : le chef de danse la journalise et continue.
 */
public interface DanseurRobot {

    /** Active les moteurs de la tête avant le premier pas. */
    void preparer();

    /** Tête sur l'axe « oui » vers un angle absolu (degrés), à une vitesse en degrés/seconde. */
    void hocherTete(float angle, float vitesse);

    /** Tête sur l'axe « non » vers un angle absolu (degrés), à une vitesse en degrés/seconde. */
    void tournerTete(float angle, float vitesse);

    /** Couleur "#RRGGBB" de toutes les LEDs. */
    void couleurLeds(String couleur);

    /** Animation du visage (nom d'un FacialEvent Buddy, ex. "SMILE"). */
    void animerVisage(String evenement);

    /** Fin normale : tête recentrée, LEDs éteintes, visage neutre. Jamais appelée après un arrêt de sécurité. */
    void finDeDanse();
}
