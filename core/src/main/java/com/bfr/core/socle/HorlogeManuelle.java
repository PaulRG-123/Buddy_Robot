package com.bfr.core.socle;

/** Horloge pilotée à la main : sert aux tests et à la démo, pour simuler le temps qui passe. */
public final class HorlogeManuelle implements Horloge {

    private long maintenantMs;

    public HorlogeManuelle(long debutMs) {
        this.maintenantMs = debutMs;
    }

    @Override
    public synchronized long maintenantMs() {
        return maintenantMs;
    }

    public synchronized void avancer(long dureeMs) {
        if (dureeMs < 0) {
            throw new IllegalArgumentException("une horloge monotone ne recule pas");
        }
        maintenantMs += dureeMs;
    }
}
