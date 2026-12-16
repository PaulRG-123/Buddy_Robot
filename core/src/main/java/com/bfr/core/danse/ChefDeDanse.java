package com.bfr.core.danse;

import com.bfr.core.socle.EntreeJournal;
import com.bfr.core.socle.EtatRobot;
import com.bfr.core.socle.Horloge;
import com.bfr.core.socle.Journal;
import com.bfr.core.socle.Superviseur;

import java.util.List;

/**
 * Orchestre la danse en musique : commande vocale -> musique -> chorégraphie calée sur le tempo.
 * <ul>
 *   <li>La danse est une mission STATIONNAIRE du socle : refusée si le robot n'est pas PRET
 *       ou si une autre mission est en cours ; un arrêt local ou un stop_mission la coupe aussitôt.</li>
 *   <li>La chorégraphie ne démarre qu'au moment où le son démarre vraiment (rappel enLecture).</li>
 *   <li>Si YouTube échoue, un morceau local de BuddyOS prend le relais une fois.</li>
 *   <li>Après un arrêt de sécurité, plus aucune commande moteur (pas de recentrage de la tête).</li>
 *   <li>Les rappels en retard d'une lecture abandonnée sont ignorés (numéro de génération).</li>
 * </ul>
 * Aucun thread interne : l'application appelle tick() régulièrement (ex. toutes les 50 ms).
 */
public final class ChefDeDanse {

    public enum Etat { REPOS, DEMARRAGE, DANSE }

    /** Durée maximale d'une danse. */
    public static final long DUREE_MAX_MS = 120_000L;
    /** Délai maximal entre la demande et le début réel du son. */
    public static final long DELAI_DEMARRAGE_MS = 15_000L;

    private final Superviseur superviseur;
    private final DanseurRobot danseur;
    private final LecteurMusique lecteurYoutube;
    private final LecteurMusique lecteurLocal;
    private final CatalogueMusique catalogue;
    private final InterpreteurVocal interpreteur;
    private final Horloge horloge;
    private final Journal journal;

    private Etat etat = Etat.REPOS;
    private Morceau morceau;
    private LecteurMusique lecteurActif;
    private List<PasDeDanse> pas;
    private int prochainPas;
    private long debutMs;
    private long demandeMs;
    private boolean secoursTente;
    private int generation;

    /** @param lecteurYoutube peut être null (pas de YouTube : uniquement les morceaux locaux) */
    public ChefDeDanse(Superviseur superviseur, DanseurRobot danseur, LecteurMusique lecteurYoutube,
                       LecteurMusique lecteurLocal, CatalogueMusique catalogue, Horloge horloge, Journal journal) {
        this.superviseur = superviseur;
        this.danseur = danseur;
        this.lecteurYoutube = lecteurYoutube;
        this.lecteurLocal = lecteurLocal;
        this.catalogue = catalogue;
        this.interpreteur = new InterpreteurVocal(catalogue);
        this.horloge = horloge;
        this.journal = journal;
    }

    public synchronized Etat etat() {
        return etat;
    }

    public synchronized Morceau morceau() {
        return morceau;
    }

    // ---------------------------------------------------------------- commandes

    /** Phrase reconnue par la reconnaissance vocale. Seule l'intention est journalisée, pas la phrase. */
    public synchronized void entendu(String phrase) {
        InterpreteurVocal.Intention intention = interpreteur.analyser(phrase);
        switch (intention.type()) {
            case ARRETER:
                ecrire("VOIX", "intention : arrêter");
                arreter("commande vocale");
                break;
            case DANSER:
                ecrire("VOIX", "intention : danser" + (intention.morceau() == null ? "" : " sur " + intention.morceau().titre()));
                demarrer(intention.morceau());
                break;
            default:
                break;
        }
    }

    /** Lance la danse. @param demande morceau voulu, ou null pour le morceau par défaut. */
    public synchronized boolean demarrer(Morceau demande) {
        if (etat != Etat.REPOS) {
            return refuser("une danse est déjà en cours");
        }
        EtatRobot e = superviseur.etat();
        if (e.supervision() != EtatRobot.Supervision.PRET) {
            return refuser("robot non prêt (" + e.supervision() + ")");
        }
        if (e.mission() == EtatRobot.Mission.EN_COURS) {
            return refuser("une autre mission est en cours");
        }
        Morceau m = demande != null ? demande : catalogue.parDefaut();
        if (m == null) {
            return refuser("aucun morceau dans le catalogue");
        }
        if (!superviseur.demarrerMission(false)) {
            return refuser("le socle refuse la mission");
        }
        secoursTente = false;
        lancer(m);
        return true;
    }

    /** Arrêt demandé (voix, bouton) : fin propre, tête recentrée. */
    public synchronized void arreter(String cause) {
        if (etat == Etat.REPOS) {
            return;
        }
        terminer(true, cause, true);
    }

    /** Pause de l'application Android : coupe la musique, aucun appel au robot (le SDK peut être indisponible). */
    public synchronized void pauseApplication() {
        if (etat == Etat.REPOS) {
            return;
        }
        generation++;
        arreterLecteur();
        superviseur.suspendreMission("pause de l'application");
        etat = Etat.REPOS;
        ecrire("DANSE", "interrompue : pause de l'application");
    }

    // ---------------------------------------------------------------- horloge de la danse

    /** À appeler régulièrement : exécute les pas dus et surveille le socle. */
    public synchronized void tick() {
        if (etat == Etat.REPOS) {
            return;
        }
        EtatRobot e = superviseur.etat();
        if (e.supervision() != EtatRobot.Supervision.PRET || e.mission() != EtatRobot.Mission.EN_COURS) {
            // Arrêt de sécurité ou stop_mission : on coupe le son, on ne bouge plus rien.
            terminer(false, "interrompue par le socle (" + e + ")", false);
            return;
        }
        long maintenant = horloge.maintenantMs();
        if (etat == Etat.DEMARRAGE) {
            if (maintenant - demandeMs > DELAI_DEMARRAGE_MS) {
                // Traité comme une erreur de lecture : YouTube muet -> secours local une fois.
                musiqueEnErreur(generation, "la musique n'a pas démarré en " + DELAI_DEMARRAGE_MS / 1000 + " s");
            }
            return;
        }
        long ecoule = maintenant - debutMs;
        if (ecoule >= DUREE_MAX_MS) {
            terminer(true, "durée maximale atteinte", true);
            return;
        }
        while (prochainPas < pas.size() && pas.get(prochainPas).instantMs() <= ecoule) {
            executer(pas.get(prochainPas++));
        }
    }

    // ---------------------------------------------------------------- musique

    private void lancer(Morceau m) {
        LecteurMusique lecteur;
        if (m.source() == Morceau.Source.YOUTUBE && lecteurYoutube == null) {
            ecrire("DANSE", "pas de lecteur YouTube : morceau local à la place");
            m = catalogue.secours();
            if (m == null) {
                terminer(false, "aucun morceau local", true);
                return;
            }
        }
        lecteur = m.source() == Morceau.Source.YOUTUBE ? lecteurYoutube : lecteurLocal;
        morceau = m;
        lecteurActif = lecteur;
        etat = Etat.DEMARRAGE;
        demandeMs = horloge.maintenantMs();
        final int gen = ++generation;
        ecrire("DANSE", "lecture demandée : " + m);
        try {
            lecteur.jouer(m, new LecteurMusique.Ecouteur() {
                @Override public void enLecture() { musiqueDemarree(gen); }
                @Override public void termine() { musiqueTerminee(gen); }
                @Override public void erreur(String cause) { musiqueEnErreur(gen, cause); }
            });
        } catch (RuntimeException ex) {
            musiqueEnErreur(gen, ex.getMessage());
        }
    }

    private synchronized void musiqueDemarree(int gen) {
        if (gen != generation || etat != Etat.DEMARRAGE) {
            return;
        }
        pas = Choregraphie.generer(morceau.bpm(), DUREE_MAX_MS);
        prochainPas = 0;
        debutMs = horloge.maintenantMs();
        etat = Etat.DANSE;
        ecrire("DANSE", "la musique joue, la chorégraphie démarre (" + morceau.bpm() + " bpm)");
        try {
            danseur.preparer();
        } catch (RuntimeException ex) {
            ecrire("ERREUR", "préparation des moteurs : " + ex.getMessage());
        }
    }

    private synchronized void musiqueTerminee(int gen) {
        if (gen != generation || etat == Etat.REPOS) {
            return;
        }
        terminer(true, "fin du morceau", true);
    }

    private synchronized void musiqueEnErreur(int gen, String cause) {
        if (gen != generation || etat == Etat.REPOS) {
            return;
        }
        ecrire("ERREUR", "musique : " + cause);
        if (!secoursTente && morceau.source() == Morceau.Source.YOUTUBE) {
            secoursTente = true;
            arreterLecteur();
            Morceau secours = catalogue.secours();
            if (secours != null) {
                ecrire("DANSE", "YouTube indisponible : morceau local à la place");
                lancer(secours);
                return;
            }
        }
        terminer(false, "musique indisponible : " + cause, true);
    }

    // ---------------------------------------------------------------- outils internes

    private void executer(PasDeDanse p) {
        try {
            switch (p.type()) {
                case HOCHER:
                    danseur.hocherTete(p.angle(), p.vitesse());
                    break;
                case TOURNER:
                    danseur.tournerTete(p.angle(), p.vitesse());
                    break;
                case LEDS:
                    danseur.couleurLeds(p.texte());
                    break;
                case VISAGE:
                    danseur.animerVisage(p.texte());
                    break;
                default:
                    break;
            }
        } catch (RuntimeException ex) {
            ecrire("ERREUR", "pas " + p + " : " + ex.getMessage());
        }
    }

    /** @param bougerEncore false après un arrêt de sécurité : aucune commande moteur. */
    private void terminer(boolean succes, String cause, boolean bougerEncore) {
        generation++;
        arreterLecteur();
        if (bougerEncore && etat == Etat.DANSE) {
            try {
                danseur.finDeDanse();
            } catch (RuntimeException ex) {
                ecrire("ERREUR", "fin de danse : " + ex.getMessage());
            }
        }
        superviseur.terminerMission(succes, "danse : " + cause);
        etat = Etat.REPOS;
        ecrire("DANSE", "fin : " + cause);
    }

    private void arreterLecteur() {
        if (lecteurActif == null) {
            return;
        }
        try {
            lecteurActif.arreter();
        } catch (RuntimeException ex) {
            ecrire("ERREUR", "arrêt de la musique : " + ex.getMessage());
        }
    }

    private boolean refuser(String raison) {
        ecrire("DANSE", "refusée : " + raison);
        return false;
    }

    private void ecrire(String type, String message) {
        journal.ecrire(new EntreeJournal(horloge.maintenantMs(), type, null, null, message));
    }
}
