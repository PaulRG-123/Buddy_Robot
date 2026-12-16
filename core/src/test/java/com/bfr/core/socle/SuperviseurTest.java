package com.bfr.core.socle;

import com.bfr.core.socle.EtatRobot.Dialogue;
import com.bfr.core.socle.EtatRobot.Mission;
import com.bfr.core.socle.EtatRobot.Mobilite;
import com.bfr.core.socle.EtatRobot.Supervision;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SuperviseurTest {

    private HorlogeManuelle horloge;
    private JournalMemoire journal;
    private Superviseur sup;

    @Before
    public void preparer() {
        horloge = new HorlogeManuelle(0);
        journal = new JournalMemoire();
        sup = new Superviseur(horloge, journal);
    }

    @Test
    public void demarreEnInitPuisPasseAPretUneSeuleFois() {
        assertEquals(Supervision.INIT, sup.etat().supervision());
        assertTrue(sup.servicesPrets());
        assertEquals(Supervision.PRET, sup.etat().supervision());
        assertFalse(sup.servicesPrets());
    }

    @Test
    public void arretStoppePuisDesarmeEtSuspendLaMission() {
        sup.servicesPrets();
        sup.armer("OP");
        assertTrue(sup.demarrerMission(true));
        assertEquals(Mobilite.ACTIVE, sup.etat().mobilite());

        sup.arreter("bouton d'arrêt");

        EtatRobot e = sup.etat();
        assertEquals(Supervision.ARRET, e.supervision());
        assertEquals(Mobilite.DESARMEE, e.mobilite());
        assertEquals(Mission.SUSPENDUE, e.mission());
        assertTrue(journal.contient("TRANSITION", "mobilite ACTIVE -> STOPPEE"));
        assertTrue(journal.contient("TRANSITION", "mobilite STOPPEE -> DESARMEE"));
        assertFalse(sup.autorisationValide("OP"));
    }

    @Test
    public void repriseExigeUneConfirmationEtNeRelanceRien() {
        sup.servicesPrets();
        sup.armer("OP");
        sup.demarrerMission(true);
        sup.arreter("test");

        assertFalse(sup.reprendre(null));
        assertFalse(sup.reprendre("   "));
        assertTrue(sup.reprendre("opérateur"));

        EtatRobot e = sup.etat();
        assertEquals(Supervision.PRET, e.supervision());
        assertEquals(Mission.SUSPENDUE, e.mission());
        assertEquals(Mobilite.DESARMEE, e.mobilite());
    }

    @Test
    public void armementRefuseHorsDePret() {
        assertFalse("pas d'armement en INIT", sup.armer("OP"));
        sup.servicesPrets();
        sup.arreter("test");
        assertFalse("pas d'armement en ARRET", sup.armer("OP"));
        sup.reprendre("op");
        assertFalse("référence vide refusée", sup.armer(""));
        assertTrue(sup.armer("OP"));
    }

    @Test
    public void missionMobileExigeDesRouesArmees() {
        sup.servicesPrets();
        assertFalse(sup.demarrerMission(true));
        assertTrue(sup.demarrerMission(false));
    }

    @Test
    public void interruptionVocaleNeTouchePasALaMission() {
        sup.servicesPrets();
        sup.demarrerMission(false);
        sup.debutParole();
        sup.interrompreDialogue("interruption régie");
        assertEquals(Dialogue.REPOS, sup.etat().dialogue());
        assertEquals(Mission.EN_COURS, sup.etat().mission());
    }

    @Test
    public void pauseApplicationDesarmeSansChangerLaSupervision() {
        sup.servicesPrets();
        sup.armer("OP");
        sup.demarrerMission(true);
        sup.pauseApplication();
        EtatRobot e = sup.etat();
        assertEquals(Supervision.PRET, e.supervision());
        assertEquals(Mobilite.DESARMEE, e.mobilite());
        assertEquals(Mission.SUSPENDUE, e.mission());
    }

    @Test
    public void unDefautNEstPasRetrogradeEnArret() {
        sup.servicesPrets();
        sup.signalerDefaut("capteur");
        sup.arreter("bouton");
        assertEquals(Supervision.DEFAUT, sup.etat().supervision());
    }

    @Test
    public void finDeMissionMobileExigeUnNouvelArmement() {
        sup.servicesPrets();
        sup.armer("OP");
        sup.demarrerMission(true);
        sup.terminerMission(true, "arrivé");
        assertEquals(Mission.TERMINEE, sup.etat().mission());
        assertEquals(Mobilite.DESARMEE, sup.etat().mobilite());
        assertFalse(sup.autorisationValide("OP"));
    }

    @Test
    public void lesTransitionsSontDatees() {
        horloge.avancer(123);
        sup.servicesPrets();
        assertEquals(123, sup.etat().depuisSupervisionMs());
        horloge.avancer(10);
        sup.arreter("test");
        assertEquals(133, sup.dernierArretMs());
    }
}
