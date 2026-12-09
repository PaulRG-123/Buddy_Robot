package com.bfr.core;

// Interface qui décrit ce que le robot sait faire.
// Notre logique métier ne connaît QUE cette interface,
// jamais le SDK Buddy directement.
public interface Robot {

    // Fait parler le robot (ou affiche le texte en simulation)
    void say(String text);

    // Fait pivoter le corps du robot sur place, de façon RELATIVE.
    // degrees > 0 : vers la droite, degrees < 0 : vers la gauche
    // (c'est BuddyRobot qui adapte ce sens à celui du vrai robot)
    void turnBody(float degrees);
}