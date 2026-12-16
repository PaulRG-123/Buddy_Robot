package com.bfr.core.danse;

import com.bfr.core.socle.EtatRobot;
import com.bfr.core.socle.HorlogeManuelle;
import com.bfr.core.socle.JournalMemoire;
import com.bfr.core.socle.Superviseur;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ChefDeDanseTest {

    /** Faux lecteur : enregistre les ordres et laisse le test déclencher les rappels. */
    static final class FauxLecteur implements LecteurMusique {
        final List<Morceau> joues = new ArrayList<>();
        int arrets;
        Ecouteur ecouteur;

        @Override public void jouer(Morceau morceau, Ecouteur ecouteur) {
            joues.add(morceau);
            this.ecouteur = ecouteur;
        }

        @Override public void arreter() {
            arrets++;
        }
    }

    /** Faux danseur : compte les gestes. */
    static final class FauxDanseur implements DanseurRobot {
        final List<String> appels = new ArrayList<>();

        @Override public void preparer() { appels.add("preparer"); }
        @Override public void hocherTete(float angle, float vitesse) { appels.add("hocher"); }
        @Override public void tournerTete(float angle, float vitesse) { appels.add("tourner"); }
        @Override public void couleurLeds(String couleur) { appels.add("leds"); }
        @Override public void animerVisage(String evenement) { appels.add("visage"); }
        @Override public void finDeDanse() { appels.add("fin"); }

        long nombre(String appel) {
            return appels.stream().filter(appel::equals).count();
        }
    }

    private HorlogeManuelle horloge;
    private Superviseur sup;
    private FauxLecteur youtube;
    private FauxLecteur local;
    private FauxDanseur danseur;
    private Morceau video;
    private ChefDeDanse chef;

    @Before
    public void preparer() {
        horloge = new HorlogeManuelle(0);
        JournalMemoire journal = new JournalMemoire();
        sup = new Superviseur(horloge, journal);
        sup.servicesPrets();
        youtube = new FauxLecteur();
        local = new FauxLecteur();
        danseur = new FauxDanseur();
        video = new Morceau("Vidéo test", Morceau.Source.YOUTUBE, "abcdefghijk", 120, "daft punk");
        CatalogueMusique catalogue = CatalogueMusique.avecMusiquesBuddyOS().ajouter(video);
        chef = new ChefDeDanse(sup, danseur, youtube, local, catalogue, horloge, journal);
    }

    private void avancer(long ms) {
        for (long t = 0; t < ms; t += 50) {
            horloge.avancer(50);
            chef.tick();
        }
    }

    @Test
    public void commandeVocaleLanceYoutubePuisLaChoregraphieAuDebutDuSon() {
        chef.entendu("TARS, danse !");
        assertEquals(1, youtube.joues.size());
        assertEquals(ChefDeDanse.Etat.DEMARRAGE, chef.etat());
        assertEquals(EtatRobot.Mission.EN_COURS, sup.etat().mission());
        assertEquals("pas de geste avant le son", 0, danseur.nombre("hocher"));

        youtube.ecouteur.enLecture();
        assertEquals(ChefDeDanse.Etat.DANSE, chef.etat());
        assertEquals(1, danseur.nombre("preparer"));

        avancer(2_000);
        assertTrue(danseur.nombre("hocher") >= 4);
        assertTrue(danseur.nombre("tourner") >= 2);
        assertEquals("jamais les roues", EtatRobot.Mobilite.DESARMEE, sup.etat().mobilite());
    }

    @Test
    public void youtubeEnPanneBasculeSurUnMorceauLocal() {
        chef.demarrer(null);
        youtube.ecouteur.erreur("vidéo non intégrable (150)");
        assertEquals(1, youtube.arrets);
        assertEquals(1, local.joues.size());
        assertEquals(Morceau.Source.LOCAL, local.joues.get(0).source());

        local.ecouteur.enLecture();
        assertEquals(ChefDeDanse.Etat.DANSE, chef.etat());
    }

    @Test
    public void secoursEnPanneAussiFinitProprement() {
        chef.demarrer(null);
        youtube.ecouteur.erreur("pas d'Internet");
        local.ecouteur.erreur("fichier absent");
        assertEquals(ChefDeDanse.Etat.REPOS, chef.etat());
        assertEquals(EtatRobot.Mission.TERMINEE, sup.etat().mission());
        assertEquals(1, local.joues.size());
    }

    @Test
    public void stopVocalArreteMusiqueEtRecentreLaTete() {
        chef.entendu("TARS danse");
        youtube.ecouteur.enLecture();
        avancer(500);
        chef.entendu("stop");
        assertEquals(ChefDeDanse.Etat.REPOS, chef.etat());
        assertEquals(1, youtube.arrets);
        assertEquals(1, danseur.nombre("fin"));
        assertEquals(EtatRobot.Mission.TERMINEE, sup.etat().mission());
    }

    @Test
    public void arretDeSecuriteCoupeLeSonSansPlusRienBouger() {
        chef.demarrer(video);
        youtube.ecouteur.enLecture();
        avancer(500);
        int gestesAvant = danseur.appels.size();

        sup.arreter("bouton d'arrêt");
        chef.tick();

        assertEquals(ChefDeDanse.Etat.REPOS, chef.etat());
        assertEquals(1, youtube.arrets);
        assertEquals("aucun geste après l'arrêt", gestesAvant, danseur.appels.size());
        assertEquals(0, danseur.nombre("fin"));
    }

    @Test
    public void rappelEnRetardDUneLectureAbandonneeIgnore() {
        chef.demarrer(video);
        LecteurMusique.Ecouteur ancien = youtube.ecouteur;
        chef.arreter("changement d'avis");
        ancien.enLecture();
        assertEquals(ChefDeDanse.Etat.REPOS, chef.etat());
        assertEquals(0, danseur.nombre("preparer"));
    }

    @Test
    public void refuseeSiRobotPasPretOuMissionEnCours() {
        sup.arreter("test");
        assertFalse(chef.demarrer(null));
        sup.reprendre("opérateur");
        sup.demarrerMission(false);
        assertFalse(chef.demarrer(null));
        assertEquals(0, youtube.joues.size());
    }

    @Test
    public void uneSeuleDanseALaFois() {
        assertTrue(chef.demarrer(null));
        assertFalse(chef.demarrer(null));
        assertEquals(1, youtube.joues.size());
    }

    @Test
    public void finDuMorceauTermineLaDanse() {
        chef.demarrer(null);
        youtube.ecouteur.enLecture();
        youtube.ecouteur.termine();
        assertEquals(ChefDeDanse.Etat.REPOS, chef.etat());
        assertEquals(1, danseur.nombre("fin"));
    }

    @Test
    public void dureeMaximaleRespectee() {
        chef.demarrer(null);
        youtube.ecouteur.enLecture();
        avancer(ChefDeDanse.DUREE_MAX_MS + 100);
        assertEquals(ChefDeDanse.Etat.REPOS, chef.etat());
    }

    @Test
    public void youtubeMuetBasculeSurLeLocalPuisAbandonneSiRienNeDemarre() {
        chef.demarrer(null);
        avancer(ChefDeDanse.DELAI_DEMARRAGE_MS + 100);
        assertEquals("secours local après le délai", 1, local.joues.size());
        assertEquals(ChefDeDanse.Etat.DEMARRAGE, chef.etat());

        avancer(ChefDeDanse.DELAI_DEMARRAGE_MS + 100);
        assertEquals(ChefDeDanse.Etat.REPOS, chef.etat());
        assertEquals("un seul secours", 1, local.joues.size());
        assertEquals("rien n'a bougé", 0, danseur.appels.size());
    }

    @Test
    public void sansLecteurYoutubeOnJoueEnLocal() {
        ChefDeDanse sansYoutube = new ChefDeDanse(sup, danseur, null, local,
                CatalogueMusique.avecMusiquesBuddyOS().ajouter(video), horloge, new JournalMemoire());
        assertTrue(sansYoutube.demarrer(video));
        assertEquals(1, local.joues.size());
        assertEquals(Morceau.Source.LOCAL, sansYoutube.morceau().source());
    }

    @Test
    public void pauseApplicationCoupeLeSonSansToucherAuRobot() {
        chef.demarrer(null);
        youtube.ecouteur.enLecture();
        avancer(200);
        int gestesAvant = danseur.appels.size();
        chef.pauseApplication();
        assertEquals(ChefDeDanse.Etat.REPOS, chef.etat());
        assertEquals(1, youtube.arrets);
        assertEquals(gestesAvant, danseur.appels.size());
        assertEquals(EtatRobot.Mission.SUSPENDUE, sup.etat().mission());
    }

    @Test
    public void phraseSansRapportIgnoree() {
        chef.entendu("bonjour tout le monde");
        assertEquals(ChefDeDanse.Etat.REPOS, chef.etat());
        assertNull(chef.morceau());
    }
}
