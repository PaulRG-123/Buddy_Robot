package com.bfr.core.socle;

import com.bfr.core.socle.EtatRobot.Dialogue;
import com.bfr.core.socle.EtatRobot.Mobilite;
import com.bfr.core.socle.EtatRobot.Supervision;

import java.util.HashMap;
import java.util.Map;

/**
 * Point d'entrée unique des commandes venant de la passerelle (Hermes / MCP) ou de la régie.
 * Applique le contrat de commandes du cahier des charges (§4 et §17) avant toute action :
 * <ol>
 *   <li>stop_mission est toujours exécuté en premier, sans autre condition ;</li>
 *   <li>un identifiant déjà traité dans la session renvoie le même résultat, sans réexécution ;</li>
 *   <li>la session doit être la session active (une ancienne réponse d'agent ne peut plus agir) ;</li>
 *   <li>validité temporelle : ttl borné, commande expirée ou antérieure au dernier arrêt refusée ;</li>
 *   <li>le robot doit être PRET (sauf get_robot_state, en lecture seule) ;</li>
 *   <li>paramètres bornés et issus des catalogues ; action mobile = autorisation opérateur valide.</li>
 * </ol>
 * Chaque résultat est journalisé avec la session et l'identifiant de commande. Thread-safe.
 */
public final class ControleurCommandes {

    /** Durée de validité maximale d'une commande. */
    public static final long TTL_MAX_MS = 30_000L;
    /** Une commande mobile expire au plus 1 s après émission (§17). */
    public static final long TTL_MAX_MOBILE_MS = 1_000L;
    /** Tolérance sur une date d'émission dans le futur (horloges légèrement décalées). */
    public static final long TOLERANCE_FUTUR_MS = 1_000L;
    /** Environ 20 secondes de parole (DIA 02). */
    public static final int TEXTE_MAX_CARACTERES = 400;

    private final Superviseur superviseur;
    private final ActionneursRobot robot;
    private final CatalogueMissions missions;
    private final Horloge horloge;
    private final Journal journal;

    private final Map<String, ResultatCommande> resultats = new HashMap<>();
    private String sessionActive;
    private String paroleEnCours;
    private String missionEnCours;

    public ControleurCommandes(Superviseur superviseur, ActionneursRobot robot, CatalogueMissions missions,
                               Horloge horloge, Journal journal) {
        this.superviseur = superviseur;
        this.robot = robot;
        this.missions = missions;
        this.horloge = horloge;
        this.journal = journal;
    }

    // ---------------------------------------------------------------- sessions

    /** Ouvre une nouvelle session : efface le contexte, coupe la parole, arrête une mission en cours. */
    public synchronized void nouvelleSession(String sessionId) {
        if (vide(sessionId)) {
            throw new IllegalArgumentException("identifiant de session vide");
        }
        couperParoleSansEchec("nouvelle session");
        if (superviseur.etat().mobilite() != Mobilite.DESARMEE) {
            arreterMoteursSansEchec("nouvelle session");
        }
        superviseur.reinitialiserSession();
        resultats.clear();
        paroleEnCours = null;
        missionEnCours = null;
        String ancienne = sessionActive;
        sessionActive = sessionId;
        ecrire("SESSION", sessionId, null, "nouvelle session (précédente : " + ancienne + ")");
    }

    public synchronized String sessionActive() {
        return sessionActive;
    }

    // ---------------------------------------------------------------- commandes

    public synchronized ResultatCommande soumettre(Commande c) {
        if (c == null || vide(c.commandeId()) || vide(c.action())) {
            ResultatCommande r = new ResultatCommande(c == null ? null : c.commandeId(), StatutCommande.REFUSEE,
                    horloge.maintenantMs(), CausesRefus.COMMANDE_MALFORMEE, null);
            return journaliser(c == null ? null : c.sessionId(), r);
        }

        ResultatCommande deja = resultats.get(c.commandeId());
        if (deja != null) {
            ecrire("DOUBLON", c.sessionId(), c.commandeId(), "déjà traitée, résultat renvoyé sans réexécution : " + deja);
            return deja;
        }

        Action action = Action.depuis(c.action());

        // 1. L'arrêt de mission passe avant tout le reste.
        if (action == Action.STOP_MISSION) {
            stopMission("stop_mission " + c.commandeId());
            ResultatCommande r = new ResultatCommande(c.commandeId(), StatutCommande.TERMINEE,
                    horloge.maintenantMs(), null, null);
            return estSessionActive(c) ? conserver(c, r) : journaliser(c.sessionId(), r);
        }

        // 2. Une commande d'une autre session est refusée et n'est pas conservée.
        if (!estSessionActive(c)) {
            return journaliser(c.sessionId(), refus(c, CausesRefus.SESSION_INVALIDE));
        }

        return conserver(c, evaluer(c, action));
    }

    private ResultatCommande evaluer(Commande c, Action action) {
        if (action == null) {
            return refus(c, CausesRefus.ACTION_INCONNUE);
        }
        long t = horloge.maintenantMs();
        if (c.ttlMs() <= 0 || c.ttlMs() > TTL_MAX_MS) {
            return refus(c, CausesRefus.TTL_INVALIDE);
        }
        if (c.emiseMs() > t + TOLERANCE_FUTUR_MS) {
            return refus(c, CausesRefus.HORODATAGE_INVALIDE);
        }
        if (t > c.emiseMs() + c.ttlMs()) {
            return refus(c, CausesRefus.EXPIREE);
        }
        if (action == Action.GET_ROBOT_STATE) {
            return new ResultatCommande(c.commandeId(), StatutCommande.TERMINEE, t, null, superviseur.etat().toString());
        }
        if (c.emiseMs() <= superviseur.dernierArretMs()) {
            return refus(c, CausesRefus.ANTERIEURE_ARRET);
        }
        if (superviseur.etat().supervision() != Supervision.PRET) {
            return refus(c, CausesRefus.ETAT_INCOMPATIBLE);
        }
        try {
            switch (action) {
                case SET_EXPRESSION:
                    return exprimer(c);
                case LOOK_AT_TARGET:
                    return regarder(c);
                case SPEAK:
                    return parler(c);
                case START_MISSION:
                    return demarrerMission(c);
                default:
                    return refus(c, CausesRefus.ACTION_INCONNUE);
            }
        } catch (RuntimeException e) {
            return new ResultatCommande(c.commandeId(), StatutCommande.ECHOUEE, horloge.maintenantMs(),
                    "erreur_robot: " + e.getMessage(), null);
        }
    }

    private ResultatCommande exprimer(Commande c) {
        Expression e = Expression.depuis(c.parametre("expression"));
        if (e == null) {
            return refus(c, CausesRefus.PARAMETRE_INVALIDE);
        }
        robot.exprimer(e);
        return terminee(c, null);
    }

    private ResultatCommande regarder(Commande c) {
        Cible cible = Cible.depuis(c.parametre("cible"));
        if (cible == null) {
            return refus(c, CausesRefus.PARAMETRE_INVALIDE);
        }
        robot.regarder(cible);
        return terminee(c, null);
    }

    private ResultatCommande parler(Commande c) {
        String texte = c.parametre("texte");
        if (vide(texte) || texte.length() > TEXTE_MAX_CARACTERES) {
            return refus(c, CausesRefus.PARAMETRE_INVALIDE);
        }
        if (superviseur.etat().dialogue() == Dialogue.PAROLE) {
            return refus(c, CausesRefus.CANAL_VOCAL_OCCUPE);
        }
        if (!superviseur.debutParole()) {
            return refus(c, CausesRefus.ETAT_INCOMPATIBLE);
        }
        try {
            robot.say(texte);
        } catch (RuntimeException e) {
            superviseur.interrompreDialogue("échec de la parole");
            throw e;
        }
        paroleEnCours = c.commandeId();
        return new ResultatCommande(c.commandeId(), StatutCommande.EN_COURS, horloge.maintenantMs(), null, null);
    }

    private ResultatCommande demarrerMission(Commande c) {
        String nom = c.parametre("mission");
        if (vide(nom) || !missions.contient(nom)) {
            return refus(c, CausesRefus.MISSION_INCONNUE);
        }
        boolean mobile = missions.estMobile(nom);
        if (mobile) {
            if (c.ttlMs() > TTL_MAX_MOBILE_MS) {
                return refus(c, CausesRefus.TTL_INVALIDE);
            }
            if (!superviseur.autorisationValide(c.autorisation())) {
                return refus(c, CausesRefus.AUTORISATION_REQUISE);
            }
        }
        if (!superviseur.demarrerMission(mobile)) {
            return refus(c, CausesRefus.ETAT_INCOMPATIBLE);
        }
        missionEnCours = c.commandeId();
        return new ResultatCommande(c.commandeId(), StatutCommande.EN_COURS, horloge.maintenantMs(), null,
                "mission " + nom + (mobile ? " (mobile)" : " (stationnaire)"));
    }

    // ---------------------------------------------------------------- retours d'exécution

    /** Appelé par l'adaptateur robot quand la synthèse vocale est finie (callback TTS). */
    public synchronized void notifierFinParole(boolean succes, String cause) {
        superviseur.finParole();
        if (paroleEnCours != null) {
            mettreAJour(paroleEnCours, succes, cause);
            paroleEnCours = null;
        }
    }

    /** Appelé par le directeur de mission quand la mission se termine, à partir des retours réels (AGT 03). */
    public synchronized void notifierFinMission(boolean succes, String cause) {
        superviseur.terminerMission(succes, cause);
        if (missionEnCours != null) {
            mettreAJour(missionEnCours, succes, cause);
            missionEnCours = null;
        }
    }

    public synchronized ResultatCommande resultat(String commandeId) {
        return resultats.get(commandeId);
    }

    // ---------------------------------------------------------------- arrêts

    /** Arrêt local (bouton, régie, chien de garde) : ne dépend ni du modèle ni du réseau (ARC-01). */
    public synchronized void arretLocal(String cause) {
        ecrire("ARRET", sessionActive, null, cause);
        arreterMoteursSansEchec(cause);
        couperParoleSansEchec(cause);
        superviseur.arreter(cause);
        interrompreEnCours("interrompue_par_arret");
    }

    /** Défaut critique : même mise en sûreté qu'un arrêt, état DEFAUT. */
    public synchronized void signalerDefaut(String cause) {
        ecrire("DEFAUT", sessionActive, null, cause);
        arreterMoteursSansEchec(cause);
        couperParoleSansEchec(cause);
        superviseur.signalerDefaut(cause);
        interrompreEnCours("interrompue_par_defaut");
    }

    /**
     * Pause de l'application Android : met à jour l'état sans appeler le robot
     * (le SDK peut déjà être indisponible dans onPause).
     */
    public synchronized void pauseApplication() {
        superviseur.pauseApplication();
        interrompreEnCours("pause_application");
    }

    private void stopMission(String cause) {
        arreterMoteursSansEchec(cause);
        superviseur.suspendreMission(cause);
        superviseur.desarmer(cause);
        if (missionEnCours != null) {
            mettreAJour(missionEnCours, false, "interrompue : " + cause);
            missionEnCours = null;
        }
    }

    private void interrompreEnCours(String cause) {
        if (paroleEnCours != null) {
            mettreAJour(paroleEnCours, false, cause);
            paroleEnCours = null;
        }
        if (missionEnCours != null) {
            mettreAJour(missionEnCours, false, cause);
            missionEnCours = null;
        }
    }

    /** Un arrêt qui échoue est un défaut critique : on ne prétend jamais que le robot est arrêté. */
    private void arreterMoteursSansEchec(String cause) {
        try {
            robot.arreterMoteurs();
        } catch (RuntimeException e) {
            ecrire("ERREUR", sessionActive, null, "arrêt moteurs en échec (" + cause + ") : " + e.getMessage());
            superviseur.signalerDefaut("arrêt moteurs en échec");
        }
    }

    private void couperParoleSansEchec(String cause) {
        try {
            robot.couperParole();
        } catch (RuntimeException e) {
            ecrire("ERREUR", sessionActive, null, "coupure de parole en échec (" + cause + ") : " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- outils internes

    private boolean estSessionActive(Commande c) {
        return sessionActive != null && sessionActive.equals(c.sessionId());
    }

    private void mettreAJour(String commandeId, boolean succes, String cause) {
        ResultatCommande ancien = resultats.get(commandeId);
        if (ancien == null || ancien.statut() != StatutCommande.EN_COURS) {
            return;
        }
        ResultatCommande nouveau = new ResultatCommande(commandeId,
                succes ? StatutCommande.TERMINEE : StatutCommande.ECHOUEE,
                horloge.maintenantMs(), cause, ancien.detail());
        resultats.put(commandeId, nouveau);
        ecrire("RESULTAT", sessionActive, commandeId, nouveau.toString());
    }

    private ResultatCommande refus(Commande c, String cause) {
        return new ResultatCommande(c.commandeId(), StatutCommande.REFUSEE, horloge.maintenantMs(), cause, null);
    }

    private ResultatCommande terminee(Commande c, String detail) {
        return new ResultatCommande(c.commandeId(), StatutCommande.TERMINEE, horloge.maintenantMs(), null, detail);
    }

    private ResultatCommande conserver(Commande c, ResultatCommande r) {
        resultats.put(c.commandeId(), r);
        return journaliser(c.sessionId(), r);
    }

    private ResultatCommande journaliser(String sessionId, ResultatCommande r) {
        ecrire("COMMANDE", sessionId, r.commandeId(), r.toString());
        return r;
    }

    private void ecrire(String type, String sessionId, String commandeId, String message) {
        journal.ecrire(new EntreeJournal(horloge.maintenantMs(), type, sessionId, commandeId, message));
    }

    private static boolean vide(String s) {
        return s == null || s.trim().isEmpty();
    }
}
