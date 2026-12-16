package com.bfr.core.socle;

/** Destination des journaux : mémoire (tests, régie), console (PC) ou Logcat (Android). */
public interface Journal {

    void ecrire(EntreeJournal entree);

    /** Journal qui affiche dans la console (sur Android, System.out arrive dans Logcat). */
    static Journal console() {
        return entree -> System.out.println(entree);
    }
}
