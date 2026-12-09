package com.bfr.core.gesture;

/** Les ordres que Buddy peut recevoir par geste. */
public enum GestureEvent {
    HELLO,   // main ouverte qui s'agite : dire bonjour
    FOLLOW,  // index levé : suivre la personne
    STOP     // main ouverte immobile : s'arrêter
}