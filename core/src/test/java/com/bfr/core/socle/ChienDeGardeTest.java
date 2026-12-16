package com.bfr.core.socle;

import com.bfr.core.socle.EtatRobot.Mobilite;
import com.bfr.core.socle.EtatRobot.Supervision;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChienDeGardeTest {

    private HorlogeManuelle horloge;
    private RobotSimule robot;
    private Superviseur sup;
    private ChienDeGarde chien;

    @Before
    public void preparer() {
        horloge = new HorlogeManuelle(0);
        JournalMemoire journal = new JournalMemoire();
        robot = new RobotSimule();
        sup = new Superviseur(horloge, journal);
        ControleurCommandes ctrl = new ControleurCommandes(sup, robot, CatalogueMissions.parDefaut(), horloge, journal);
        chien = new ChienDeGarde(ctrl, horloge, journal);
        sup.servicesPrets();
        ctrl.nouvelleSession("s1");
    }

    @Test
    public void inactifTantQueLaRegieNEstPasConnectee() {
        horloge.avancer(10_000);
        assertFalse(chien.verifier());
        assertEquals(Supervision.PRET, sup.etat().supervision());
    }

    @Test
    public void battementsReguliersNeDeclenchentRien() {
        chien.battement();
        for (int i = 0; i < 20; i++) {
            horloge.avancer(ChienDeGarde.PERIODE_BATTEMENT_MS);
            chien.battement();
            assertFalse(chien.verifier());
        }
        assertEquals(Supervision.PRET, sup.etat().supervision());
    }

    @Test
    public void perteDeLiaisonDeplusDUneSecondeArreteEtDesarme() {
        chien.battement();
        sup.armer("OP");
        horloge.avancer(1_000);
        assertFalse("exactement 1 s : pas encore une perte", chien.verifier());
        horloge.avancer(1);
        assertTrue(chien.verifier());

        assertEquals(Supervision.ARRET, sup.etat().supervision());
        assertEquals(Mobilite.DESARMEE, sup.etat().mobilite());
        assertEquals(1, robot.nombreAppels("arreterMoteurs"));
    }

    @Test
    public void unSeulArretParCoupure() {
        chien.battement();
        horloge.avancer(1_500);
        assertTrue(chien.verifier());
        horloge.avancer(500);
        assertFalse(chien.verifier());
        assertEquals(1, robot.nombreAppels("arreterMoteurs"));
    }

    @Test
    public void retourDeLiaisonNeRelanceRien() {
        chien.battement();
        horloge.avancer(1_500);
        chien.verifier();
        chien.battement();
        assertFalse(chien.liaisonPerdue());
        assertEquals("la reprise exige une confirmation opérateur", Supervision.ARRET, sup.etat().supervision());
    }
}
