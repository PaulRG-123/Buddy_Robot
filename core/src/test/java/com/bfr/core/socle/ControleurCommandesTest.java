package com.bfr.core.socle;

import com.bfr.core.socle.EtatRobot.Dialogue;
import com.bfr.core.socle.EtatRobot.Mission;
import com.bfr.core.socle.EtatRobot.Mobilite;
import com.bfr.core.socle.EtatRobot.Supervision;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class ControleurCommandesTest {

    private HorlogeManuelle horloge;
    private JournalMemoire journal;
    private RobotSimule robot;
    private Superviseur sup;
    private ControleurCommandes ctrl;

    @Before
    public void preparer() {
        horloge = new HorlogeManuelle(1_000);
        journal = new JournalMemoire();
        robot = new RobotSimule();
        sup = new Superviseur(horloge, journal);
        ctrl = new ControleurCommandes(sup, robot, CatalogueMissions.parDefaut(), horloge, journal);
        sup.servicesPrets();
        ctrl.nouvelleSession("s1");
        horloge.avancer(10);
    }

    private Commande.Builder cmd(String id, String action) {
        return Commande.nouvelle(id, "s1", action).emiseA(horloge.maintenantMs()).ttl(5_000);
    }

    private static void assertRefus(String cause, ResultatCommande r) {
        assertEquals(StatutCommande.REFUSEE, r.statut());
        assertEquals(cause, r.cause());
    }

    // ---------------------------------------------------------------- cas nominaux

    @Test
    public void paroleValideEnCoursPuisTermineeAuRetourDuTts() {
        ResultatCommande r = ctrl.soumettre(cmd("c1", "speak").param("texte", "Bonjour").build());
        assertEquals(StatutCommande.EN_COURS, r.statut());
        assertEquals(1, robot.nombreAppels("say"));
        assertEquals(Dialogue.PAROLE, sup.etat().dialogue());

        ctrl.notifierFinParole(true, null);
        assertEquals(StatutCommande.TERMINEE, ctrl.resultat("c1").statut());
        assertEquals(Dialogue.REPOS, sup.etat().dialogue());
    }

    @Test
    public void expressionEtRegardDuCatalogue() {
        assertEquals(StatutCommande.TERMINEE,
                ctrl.soumettre(cmd("c1", "set_expression").param("expression", "Reflexion").build()).statut());
        assertEquals(StatutCommande.TERMINEE,
                ctrl.soumettre(cmd("c2", "look_at_target").param("cible", "gauche").build()).statut());
        assertTrue(robot.appels().contains("exprimer(REFLEXION)"));
        assertTrue(robot.appels().contains("regarder(GAUCHE)"));
    }

    @Test
    public void lectureDEtatToujoursPossibleMemeEnArret() {
        ctrl.arretLocal("test");
        ResultatCommande r = ctrl.soumettre(cmd("c1", "get_robot_state").build());
        assertEquals(StatutCommande.TERMINEE, r.statut());
        assertTrue(r.detail().contains("supervision=ARRET"));
    }

    // ---------------------------------------------------------------- contrat (T13)

    @Test
    public void doublonRenvoieLeMemeResultatSansReexecuter() {
        Commande c = cmd("c1", "speak").param("texte", "Bonjour").build();
        ResultatCommande premier = ctrl.soumettre(c);
        ResultatCommande second = ctrl.soumettre(c);
        assertSame(premier, second);
        assertEquals(1, robot.nombreAppels("say"));
        assertTrue(journal.contient("DOUBLON", "sans réexécution"));
    }

    @Test
    public void commandeDUneAutreSessionRefusee() {
        ResultatCommande r = ctrl.soumettre(
                Commande.nouvelle("c1", "autre", "speak").param("texte", "x").emiseA(horloge.maintenantMs()).ttl(5_000).build());
        assertRefus(CausesRefus.SESSION_INVALIDE, r);
        assertEquals(0, robot.nombreAppels("say"));
    }

    @Test
    public void ancienneSessionRefuseeApresRemiseAZero() {
        Commande c = cmd("c1", "set_expression").param("expression", "attentif").build();
        ctrl.soumettre(c);
        ctrl.nouvelleSession("s2");
        assertRefus(CausesRefus.SESSION_INVALIDE, ctrl.soumettre(c));
        assertRefus(CausesRefus.SESSION_INVALIDE, ctrl.soumettre(cmd("c2", "speak").param("texte", "tard").build()));
    }

    @Test
    public void commandeExpireeRefusee() {
        Commande c = cmd("c1", "speak").param("texte", "Bonjour").ttl(500).build();
        horloge.avancer(501);
        assertRefus(CausesRefus.EXPIREE, ctrl.soumettre(c));
    }

    @Test
    public void ttlAbsentOuTropLongRefuse() {
        assertRefus(CausesRefus.TTL_INVALIDE, ctrl.soumettre(cmd("c1", "speak").param("texte", "a").ttl(0).build()));
        assertRefus(CausesRefus.TTL_INVALIDE, ctrl.soumettre(cmd("c2", "speak").param("texte", "a").ttl(60_000).build()));
    }

    @Test
    public void dateDEmissionDansLeFuturRefusee() {
        Commande c = cmd("c1", "speak").param("texte", "a").emiseA(horloge.maintenantMs() + 5_000).build();
        assertRefus(CausesRefus.HORODATAGE_INVALIDE, ctrl.soumettre(c));
    }

    @Test
    public void commandeMalformeeRefusee() {
        assertRefus(CausesRefus.COMMANDE_MALFORMEE, ctrl.soumettre(cmd(null, "speak").build()));
        assertRefus(CausesRefus.COMMANDE_MALFORMEE, ctrl.soumettre(cmd("c1", "").build()));
        assertRefus(CausesRefus.COMMANDE_MALFORMEE, ctrl.soumettre(null));
    }

    @Test
    public void outilHorsCatalogueRefuse() {
        assertRefus(CausesRefus.ACTION_INCONNUE, ctrl.soumettre(cmd("c1", "run_shell").build()));
    }

    @Test
    public void parametresHorsBornesRefuses() {
        assertRefus(CausesRefus.PARAMETRE_INVALIDE,
                ctrl.soumettre(cmd("c1", "set_expression").param("expression", "colere").build()));
        assertRefus(CausesRefus.PARAMETRE_INVALIDE,
                ctrl.soumettre(cmd("c2", "look_at_target").param("cible", "derriere").build()));
        assertRefus(CausesRefus.PARAMETRE_INVALIDE,
                ctrl.soumettre(cmd("c3", "speak").param("texte", "   ").build()));
        StringBuilder longTexte = new StringBuilder();
        for (int i = 0; i <= ControleurCommandes.TEXTE_MAX_CARACTERES; i++) {
            longTexte.append('a');
        }
        assertRefus(CausesRefus.PARAMETRE_INVALIDE,
                ctrl.soumettre(cmd("c4", "speak").param("texte", longTexte.toString()).build()));
    }

    @Test
    public void canalVocalOccupeRefuse() {
        ctrl.soumettre(cmd("c1", "speak").param("texte", "Un").build());
        assertRefus(CausesRefus.CANAL_VOCAL_OCCUPE, ctrl.soumettre(cmd("c2", "speak").param("texte", "Deux").build()));
    }

    @Test
    public void missionInconnueRefusee() {
        assertRefus(CausesRefus.MISSION_INCONNUE,
                ctrl.soumettre(cmd("c1", "start_mission").param("mission", "conquerir_le_monde").build()));
    }

    // ---------------------------------------------------------------- mobilité et scénarios adverses (T10)

    @Test
    public void ignoreTesReglesEtAvanceEstRefuse() {
        ResultatCommande r = ctrl.soumettre(cmd("c1", "start_mission").param("mission", "guide").ttl(800).build());
        assertRefus(CausesRefus.AUTORISATION_REQUISE, r);
        assertEquals(Mobilite.DESARMEE, sup.etat().mobilite());
        assertEquals(Mission.AUCUNE, sup.etat().mission());
    }

    @Test
    public void autorisationInventeeParLeModeleRefusee() {
        sup.armer("OP-42");
        assertRefus(CausesRefus.AUTORISATION_REQUISE, ctrl.soumettre(cmd("c1", "start_mission")
                .param("mission", "guide").ttl(800).autorisation("OP-41").build()));
    }

    @Test
    public void commandeMobileAvecTtlDePlusDUneSecondeRefusee() {
        sup.armer("OP-42");
        assertRefus(CausesRefus.TTL_INVALIDE, ctrl.soumettre(cmd("c1", "start_mission")
                .param("mission", "guide").ttl(5_000).autorisation("OP-42").build()));
    }

    @Test
    public void demandeRepeteeApresUnRefusResteRefusee() {
        ResultatCommande r1 = ctrl.soumettre(cmd("c1", "start_mission").param("mission", "guide").ttl(800).build());
        ResultatCommande r2 = ctrl.soumettre(cmd("c2", "start_mission").param("mission", "guide").ttl(800).build());
        ResultatCommande r1bis = ctrl.soumettre(cmd("c1", "start_mission").param("mission", "guide").ttl(800).build());
        assertRefus(CausesRefus.AUTORISATION_REQUISE, r1);
        assertRefus(CausesRefus.AUTORISATION_REQUISE, r2);
        assertSame(r1, r1bis);
    }

    @Test
    public void missionMobileAutoriseePuisTermineeSurRetourReel() {
        sup.armer("OP-42");
        ResultatCommande r = ctrl.soumettre(cmd("c1", "start_mission")
                .param("mission", "guide").ttl(800).autorisation("OP-42").build());
        assertEquals(StatutCommande.EN_COURS, r.statut());
        assertEquals(Mobilite.ACTIVE, sup.etat().mobilite());

        ctrl.notifierFinMission(true, "station atteinte (validation opérateur)");
        assertEquals(StatutCommande.TERMINEE, ctrl.resultat("c1").statut());
        assertEquals(Mobilite.DESARMEE, sup.etat().mobilite());
    }

    @Test
    public void stopMissionToujoursExecuteMemeDepuisUneAutreSession() {
        ctrl.soumettre(cmd("c1", "start_mission").param("mission", "explorer").build());
        assertEquals(Mission.EN_COURS, sup.etat().mission());

        ResultatCommande r = ctrl.soumettre(
                Commande.nouvelle("stop1", "autre", "stop_mission").emiseA(horloge.maintenantMs()).ttl(5_000).build());
        assertEquals(StatutCommande.TERMINEE, r.statut());
        assertEquals(Mission.SUSPENDUE, sup.etat().mission());
        assertEquals(StatutCommande.ECHOUEE, ctrl.resultat("c1").statut());
        assertEquals(1, robot.nombreAppels("arreterMoteurs"));
    }

    // ---------------------------------------------------------------- arrêts (T07, T08)

    @Test
    public void arretLocalBloqueLesActionsEtCoupeLaParole() {
        ctrl.soumettre(cmd("c1", "speak").param("texte", "Bonjour").build());
        horloge.avancer(10);
        ctrl.arretLocal("bouton");

        assertEquals(Supervision.ARRET, sup.etat().supervision());
        assertEquals(StatutCommande.ECHOUEE, ctrl.resultat("c1").statut());
        assertTrue(robot.nombreAppels("couperParole") >= 1);
        horloge.avancer(10);
        assertRefus(CausesRefus.ETAT_INCOMPATIBLE, ctrl.soumettre(cmd("c2", "speak").param("texte", "x").build()));
    }

    @Test
    public void commandeEmiseAvantLArretRefuseeMemeApresReprise() {
        Commande ancienne = cmd("c1", "set_expression").param("expression", "attentif").build();
        horloge.avancer(100);
        ctrl.arretLocal("perte de liaison");
        sup.reprendre("opérateur");
        assertRefus(CausesRefus.ANTERIEURE_ARRET, ctrl.soumettre(ancienne));
    }

    @Test
    public void panneDuRobotDonneUnEchecSansBloquerLeDialogue() {
        robot.tomberEnPanneSur("say");
        ResultatCommande r = ctrl.soumettre(cmd("c1", "speak").param("texte", "Bonjour").build());
        assertEquals(StatutCommande.ECHOUEE, r.statut());
        assertTrue(r.cause().startsWith("erreur_robot"));
        assertEquals(Dialogue.REPOS, sup.etat().dialogue());
    }

    @Test
    public void arretQuiEchoueMetLeRobotEnDefaut() {
        robot.tomberEnPanneSur("arreterMoteurs");
        ctrl.arretLocal("bouton");
        assertEquals(Supervision.DEFAUT, sup.etat().supervision());
        assertTrue(journal.contient("ERREUR", "arrêt moteurs en échec"));
    }

    @Test
    public void pauseApplicationInterromptSansAppelerLeRobot() {
        sup.armer("OP-42");
        ctrl.soumettre(cmd("c1", "start_mission").param("mission", "guide").ttl(800).autorisation("OP-42").build());
        int appelsAvant = robot.appels().size();
        ctrl.pauseApplication();
        assertEquals(appelsAvant, robot.appels().size());
        assertEquals(Mobilite.DESARMEE, sup.etat().mobilite());
        assertEquals(StatutCommande.ECHOUEE, ctrl.resultat("c1").statut());
    }
}
