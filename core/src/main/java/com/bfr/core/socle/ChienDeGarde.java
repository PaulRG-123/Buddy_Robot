package com.bfr.core.socle;

/**
 * Surveillance de la liaison régie–robot (MOB 07) : la régie envoie un battement toutes les 200 ms ;
 * sans battement pendant plus d'une seconde, arrêt local et désarmement.
 * <p>
 * Le chien de garde ne s'active qu'au premier battement (avant, aucune régie n'est connectée).
 * Le retour de la liaison ne relance rien : la reprise passe par une confirmation opérateur.
 * Il ne crée pas de thread : l'application appelle verifier() régulièrement (ex. toutes les 100 ms).
 */
public final class ChienDeGarde {

    public static final long PERIODE_BATTEMENT_MS = 200L;
    public static final long DELAI_PERTE_MS = 1_000L;

    private final ControleurCommandes controleur;
    private final Horloge horloge;
    private final Journal journal;

    private boolean actif;
    private boolean liaisonPerdue;
    private long dernierBattementMs;

    public ChienDeGarde(ControleurCommandes controleur, Horloge horloge, Journal journal) {
        this.controleur = controleur;
        this.horloge = horloge;
        this.journal = journal;
    }

    /** Battement reçu de la régie. */
    public synchronized void battement() {
        dernierBattementMs = horloge.maintenantMs();
        if (!actif) {
            actif = true;
            ecrire("liaison régie établie, surveillance active");
        } else if (liaisonPerdue) {
            liaisonPerdue = false;
            ecrire("liaison régie rétablie : aucune reprise automatique, confirmation opérateur requise");
        }
    }

    /** À appeler périodiquement. Retourne true si une perte de liaison vient d'être détectée. */
    public synchronized boolean verifier() {
        if (!actif || liaisonPerdue) {
            return false;
        }
        long ecart = horloge.maintenantMs() - dernierBattementMs;
        if (ecart <= DELAI_PERTE_MS) {
            return false;
        }
        liaisonPerdue = true;
        ecrire("perte de liaison régie : " + ecart + " ms sans battement");
        controleur.arretLocal("perte de liaison régie (" + ecart + " ms sans battement)");
        return true;
    }

    public synchronized boolean liaisonPerdue() {
        return liaisonPerdue;
    }

    private void ecrire(String message) {
        journal.ecrire(new EntreeJournal(horloge.maintenantMs(), "LIAISON", null, null, message));
    }
}
