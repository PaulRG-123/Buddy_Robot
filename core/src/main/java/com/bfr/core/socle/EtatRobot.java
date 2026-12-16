package com.bfr.core.socle;

/**
 * Photo instantanée de l'état du robot, selon les quatre dimensions du cahier des charges (§17, précisé §23) :
 * supervision, dialogue, mission et mobilité. Chaque dimension garde la date de sa dernière transition.
 */
public final class EtatRobot {

    /** États de supervision : seul PRET autorise des actions. */
    public enum Supervision { INIT, PRET, ARRET, DEFAUT }

    /** Activité de dialogue : Buddy peut parler pendant une mission. */
    public enum Dialogue { REPOS, ECOUTE, TRAITEMENT, PAROLE }

    /** Avancement de la mission. PLANIFIEE est réservé au futur directeur de mission (LT-05). */
    public enum Mission { AUCUNE, PLANIFIEE, EN_COURS, SUSPENDUE, TERMINEE }

    /** Mobilité : les roues ne bougent qu'à l'état ACTIVE, après armement par l'opérateur. */
    public enum Mobilite { DESARMEE, ARMEE, ACTIVE, STOPPEE }

    private final Supervision supervision;
    private final Dialogue dialogue;
    private final Mission mission;
    private final Mobilite mobilite;
    private final long depuisSupervisionMs;
    private final long depuisDialogueMs;
    private final long depuisMissionMs;
    private final long depuisMobiliteMs;

    EtatRobot(Supervision supervision, Dialogue dialogue, Mission mission, Mobilite mobilite,
              long depuisSupervisionMs, long depuisDialogueMs, long depuisMissionMs, long depuisMobiliteMs) {
        this.supervision = supervision;
        this.dialogue = dialogue;
        this.mission = mission;
        this.mobilite = mobilite;
        this.depuisSupervisionMs = depuisSupervisionMs;
        this.depuisDialogueMs = depuisDialogueMs;
        this.depuisMissionMs = depuisMissionMs;
        this.depuisMobiliteMs = depuisMobiliteMs;
    }

    public Supervision supervision() { return supervision; }
    public Dialogue dialogue() { return dialogue; }
    public Mission mission() { return mission; }
    public Mobilite mobilite() { return mobilite; }
    public long depuisSupervisionMs() { return depuisSupervisionMs; }
    public long depuisDialogueMs() { return depuisDialogueMs; }
    public long depuisMissionMs() { return depuisMissionMs; }
    public long depuisMobiliteMs() { return depuisMobiliteMs; }

    @Override
    public String toString() {
        return "supervision=" + supervision + " dialogue=" + dialogue
                + " mission=" + mission + " mobilite=" + mobilite;
    }
}
