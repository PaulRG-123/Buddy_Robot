package com.bfr.core.socle;

/**
 * Horloge monotone en millisecondes.
 * Monotone = elle ne recule jamais, même si l'heure du système change :
 * la supervision des arrêts ne doit pas dépendre de l'heure murale (cahier des charges §17).
 * Injectée partout pour pouvoir tester avec une horloge manuelle.
 */
public interface Horloge {

    long maintenantMs();

    /** Horloge réelle, basée sur System.nanoTime(). */
    static Horloge systeme() {
        return () -> System.nanoTime() / 1_000_000L;
    }
}
