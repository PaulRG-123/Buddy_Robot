package com.bfr.core.socle;

import com.bfr.core.socle.EtatRobot.Dialogue;
import com.bfr.core.socle.EtatRobot.Mission;
import com.bfr.core.socle.EtatRobot.Mobilite;
import com.bfr.core.socle.EtatRobot.Supervision;

/**
 * Machine à états du robot : la seule classe qui modifie l'état.
 * Elle applique les règles de sécurité du cahier des charges (§17 et §23) :
 * <ul>
 *   <li>ARRET ou DEFAUT : mobilité STOPPEE puis DESARMEE, mission suspendue, parole coupée ;</li>
 *   <li>sortir d'ARRET ou DEFAUT exige une confirmation opérateur, et ne relance aucune mission ;</li>
 *   <li>les roues ne s'arment que sur une référence fournie par l'opérateur (jamais par le modèle) ;</li>
 *   <li>une interruption vocale annule le tour de parole sans toucher à la mission ;</li>
 *   <li>une pause de l'application désarme le mouvement (T08).</li>
 * </ul>
 * Chaque transition est journalisée avec sa cause. Thread-safe.
 */
public final class Superviseur {

    private final Horloge horloge;
    private final Journal journal;

    private Supervision supervision = Supervision.INIT;
    private Dialogue dialogue = Dialogue.REPOS;
    private Mission mission = Mission.AUCUNE;
    private Mobilite mobilite = Mobilite.DESARMEE;
    private boolean missionMobile;
    private String referenceArmement;
    private long depuisSupervisionMs;
    private long depuisDialogueMs;
    private long depuisMissionMs;
    private long depuisMobiliteMs;
    private long dernierArretMs = Long.MIN_VALUE;

    public Superviseur(Horloge horloge, Journal journal) {
        this.horloge = horloge;
        this.journal = journal;
        long t = horloge.maintenantMs();
        depuisSupervisionMs = t;
        depuisDialogueMs = t;
        depuisMissionMs = t;
        depuisMobiliteMs = t;
    }

    public synchronized EtatRobot etat() {
        return new EtatRobot(supervision, dialogue, mission, mobilite,
                depuisSupervisionMs, depuisDialogueMs, depuisMissionMs, depuisMobiliteMs);
    }

    /** Date du dernier arrêt ou défaut : toute commande émise avant est périmée. */
    public synchronized long dernierArretMs() {
        return dernierArretMs;
    }

    // ---------------------------------------------------------------- supervision

    /** À appeler quand les services Buddy sont prêts (onSDKReady). INIT -> PRET, une seule fois. */
    public synchronized boolean servicesPrets() {
        if (supervision != Supervision.INIT) {
            return refuser("servicesPrets", "supervision=" + supervision);
        }
        changerSupervision(Supervision.PRET, "services Buddy prêts");
        return true;
    }

    /** Arrêt (opérateur, bouton local, perte de liaison) : toujours accepté. */
    public synchronized void arreter(String cause) {
        mettreEnSurete(Supervision.ARRET, cause);
    }

    /** Défaut critique : toujours accepté, plus grave qu'un arrêt. */
    public synchronized void signalerDefaut(String cause) {
        mettreEnSurete(Supervision.DEFAUT, cause);
    }

    /** Sortie d'ARRET ou DEFAUT vers PRET. Exige une confirmation opérateur ; la mission reste suspendue. */
    public synchronized boolean reprendre(String confirmationOperateur) {
        if (supervision != Supervision.ARRET && supervision != Supervision.DEFAUT) {
            return refuser("reprendre", "supervision=" + supervision);
        }
        if (vide(confirmationOperateur)) {
            return refuser("reprendre", "confirmation opérateur absente");
        }
        changerSupervision(Supervision.PRET, "reprise confirmée par " + confirmationOperateur);
        return true;
    }

    private void mettreEnSurete(Supervision cible, String cause) {
        couperMobilite(cause);
        if (mission == Mission.EN_COURS || mission == Mission.PLANIFIEE) {
            changerMission(Mission.SUSPENDUE, cause);
        }
        if (dialogue != Dialogue.REPOS) {
            changerDialogue(Dialogue.REPOS, cause);
        }
        // Un défaut n'est jamais "rétrogradé" en simple arrêt.
        boolean garderDefaut = supervision == Supervision.DEFAUT && cible == Supervision.ARRET;
        if (supervision != cible && !garderDefaut) {
            changerSupervision(cible, cause);
        }
        dernierArretMs = horloge.maintenantMs();
    }

    // ---------------------------------------------------------------- mobilité

    /** Armement des roues par la régie. La référence sert ensuite d'autorisation pour les commandes mobiles. */
    public synchronized boolean armer(String referenceOperateur) {
        if (supervision != Supervision.PRET) {
            return refuser("armer", "supervision=" + supervision);
        }
        if (mobilite != Mobilite.DESARMEE) {
            return refuser("armer", "mobilite=" + mobilite);
        }
        if (vide(referenceOperateur)) {
            return refuser("armer", "référence opérateur absente");
        }
        referenceArmement = referenceOperateur;
        changerMobilite(Mobilite.ARMEE, "armement opérateur");
        return true;
    }

    public synchronized void desarmer(String cause) {
        couperMobilite(cause);
        if (mission == Mission.EN_COURS && missionMobile) {
            changerMission(Mission.SUSPENDUE, cause);
        }
    }

    /** Vrai si la mobilité est armée et que la référence correspond à l'armement opérateur en cours. */
    public synchronized boolean autorisationValide(String reference) {
        return (mobilite == Mobilite.ARMEE || mobilite == Mobilite.ACTIVE)
                && referenceArmement != null
                && referenceArmement.equals(reference);
    }

    private void couperMobilite(String cause) {
        if (mobilite == Mobilite.ACTIVE || mobilite == Mobilite.ARMEE) {
            changerMobilite(Mobilite.STOPPEE, cause);
        }
        if (mobilite != Mobilite.DESARMEE) {
            changerMobilite(Mobilite.DESARMEE, cause);
        }
        referenceArmement = null;
    }

    // ---------------------------------------------------------------- dialogue

    public synchronized boolean debutEcoute() {
        if (supervision != Supervision.PRET || dialogue != Dialogue.REPOS) {
            return refuser("debutEcoute", "supervision=" + supervision + " dialogue=" + dialogue);
        }
        changerDialogue(Dialogue.ECOUTE, "tour de parole attribué");
        return true;
    }

    public synchronized boolean debutTraitement() {
        if (supervision != Supervision.PRET || dialogue != Dialogue.ECOUTE) {
            return refuser("debutTraitement", "supervision=" + supervision + " dialogue=" + dialogue);
        }
        changerDialogue(Dialogue.TRAITEMENT, "réponse en préparation");
        return true;
    }

    public synchronized boolean debutParole() {
        if (supervision != Supervision.PRET || dialogue == Dialogue.PAROLE) {
            return refuser("debutParole", "supervision=" + supervision + " dialogue=" + dialogue);
        }
        changerDialogue(Dialogue.PAROLE, "restitution vocale");
        return true;
    }

    public synchronized void finParole() {
        if (dialogue == Dialogue.PAROLE) {
            changerDialogue(Dialogue.REPOS, "fin de parole");
        }
    }

    /** Interruption (régie ou visiteur) : annule le tour, ne touche pas à la mission. */
    public synchronized void interrompreDialogue(String cause) {
        if (dialogue != Dialogue.REPOS) {
            changerDialogue(Dialogue.REPOS, cause);
        }
    }

    // ---------------------------------------------------------------- mission

    /** Démarre une mission. Une mission mobile exige des roues armées, qui passent alors à ACTIVE. */
    public synchronized boolean demarrerMission(boolean mobile) {
        if (supervision != Supervision.PRET) {
            return refuser("demarrerMission", "supervision=" + supervision);
        }
        if (mission == Mission.EN_COURS) {
            return refuser("demarrerMission", "une mission est déjà en cours");
        }
        if (mobile && mobilite != Mobilite.ARMEE) {
            return refuser("demarrerMission", "mobilité non armée (" + mobilite + ")");
        }
        missionMobile = mobile;
        if (mobile) {
            changerMobilite(Mobilite.ACTIVE, "mission mobile");
        }
        changerMission(Mission.EN_COURS, mobile ? "mission mobile" : "mission stationnaire");
        return true;
    }

    /** Fin de mission. Après une mission mobile, tout nouveau déplacement exige un nouvel armement (AGT 04). */
    public synchronized void terminerMission(boolean succes, String cause) {
        if (mission != Mission.EN_COURS) {
            return;
        }
        if (missionMobile) {
            couperMobilite("fin de mission : nouvel armement requis");
        }
        changerMission(Mission.TERMINEE, (succes ? "succès" : "échec") + (cause == null ? "" : " : " + cause));
        missionMobile = false;
    }

    public synchronized void suspendreMission(String cause) {
        if (mission == Mission.EN_COURS || mission == Mission.PLANIFIEE) {
            if (missionMobile) {
                couperMobilite(cause);
            }
            changerMission(Mission.SUSPENDUE, cause);
        }
    }

    // ---------------------------------------------------------------- session et cycle de vie

    /** Remise à zéro de session : dialogue au repos, plus de mission, roues désarmées. La supervision ne change pas. */
    public synchronized void reinitialiserSession() {
        couperMobilite("remise à zéro de session");
        if (mission != Mission.AUCUNE) {
            changerMission(Mission.AUCUNE, "remise à zéro de session");
        }
        missionMobile = false;
        if (dialogue != Dialogue.REPOS) {
            changerDialogue(Dialogue.REPOS, "remise à zéro de session");
        }
    }

    /** Pause Android (onPause) : désarme et suspend ; la reprise de l'activité ne relance rien (T08). */
    public synchronized void pauseApplication() {
        couperMobilite("pause de l'application");
        if (mission == Mission.EN_COURS || mission == Mission.PLANIFIEE) {
            changerMission(Mission.SUSPENDUE, "pause de l'application");
        }
        if (dialogue != Dialogue.REPOS) {
            changerDialogue(Dialogue.REPOS, "pause de l'application");
        }
    }

    // ---------------------------------------------------------------- outils internes

    private void changerSupervision(Supervision nouvel, String cause) {
        journaliser("supervision", supervision, nouvel, cause);
        supervision = nouvel;
        depuisSupervisionMs = horloge.maintenantMs();
    }

    private void changerDialogue(Dialogue nouvel, String cause) {
        journaliser("dialogue", dialogue, nouvel, cause);
        dialogue = nouvel;
        depuisDialogueMs = horloge.maintenantMs();
    }

    private void changerMission(Mission nouvel, String cause) {
        journaliser("mission", mission, nouvel, cause);
        mission = nouvel;
        depuisMissionMs = horloge.maintenantMs();
    }

    private void changerMobilite(Mobilite nouvel, String cause) {
        journaliser("mobilite", mobilite, nouvel, cause);
        mobilite = nouvel;
        depuisMobiliteMs = horloge.maintenantMs();
    }

    private void journaliser(String dimension, Object avant, Object apres, String cause) {
        journal.ecrire(new EntreeJournal(horloge.maintenantMs(), "TRANSITION", null, null,
                dimension + " " + avant + " -> " + apres + " (" + cause + ")"));
    }

    private boolean refuser(String operation, String raison) {
        journal.ecrire(new EntreeJournal(horloge.maintenantMs(), "REFUS_ETAT", null, null,
                operation + " refusé : " + raison));
        return false;
    }

    private static boolean vide(String s) {
        return s == null || s.trim().isEmpty();
    }
}
