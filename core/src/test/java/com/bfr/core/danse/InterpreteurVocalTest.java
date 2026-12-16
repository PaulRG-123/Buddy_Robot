package com.bfr.core.danse;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class InterpreteurVocalTest {

    private Morceau daftPunk;
    private InterpreteurVocal interpreteur;

    @Before
    public void preparer() {
        daftPunk = new Morceau("Daft Punk", Morceau.Source.YOUTUBE, "abcdefghijk", 123, "daft punk");
        CatalogueMusique catalogue = CatalogueMusique.avecMusiquesBuddyOS().ajouter(daftPunk);
        interpreteur = new InterpreteurVocal(catalogue);
    }

    private InterpreteurVocal.Type type(String phrase) {
        return interpreteur.analyser(phrase).type();
    }

    @Test
    public void danserAvecLeNomDuRobot() {
        assertEquals(InterpreteurVocal.Type.DANSER, type("TARS, danse !"));
        assertEquals(InterpreteurVocal.Type.DANSER, type("Buddy mets de la musique"));
        assertEquals(InterpreteurVocal.Type.DANSER, type("tars tu peux danser"));
    }

    @Test
    public void danserSansLeNomNeDeclencheRien() {
        assertEquals(InterpreteurVocal.Type.AUCUNE, type("elle danse très bien"));
    }

    @Test
    public void danserSansNomAccepteSiDesactive() {
        InterpreteurVocal sansNom = new InterpreteurVocal(CatalogueMusique.avecMusiquesBuddyOS(), false);
        assertEquals(InterpreteurVocal.Type.DANSER, sansNom.analyser("danse").type());
    }

    @Test
    public void arretToujoursEcouteEtPrioritaire() {
        assertEquals(InterpreteurVocal.Type.ARRETER, type("Arrête !"));
        assertEquals(InterpreteurVocal.Type.ARRETER, type("stop"));
        assertEquals(InterpreteurVocal.Type.ARRETER, type("TARS arrête de danser"));
        assertEquals(InterpreteurVocal.Type.ARRETER, type("Ça suffit"));
    }

    @Test
    public void morceauDemandeParSesMotsCles() {
        InterpreteurVocal.Intention i = interpreteur.analyser("TARS, danse sur Daft-Punk");
        assertEquals(InterpreteurVocal.Type.DANSER, i.type());
        assertSame(daftPunk, i.morceau());
        assertNull(interpreteur.analyser("TARS danse").morceau());
    }

    @Test
    public void phraseVideOuAbsente() {
        assertEquals(InterpreteurVocal.Type.AUCUNE, type(null));
        assertEquals(InterpreteurVocal.Type.AUCUNE, type("   "));
        assertEquals(InterpreteurVocal.Type.AUCUNE, type("bonjour tars"));
    }

    @Test
    public void motsEntiersSeulement() {
        // « stopper » ou « arrêtoir » ne sont pas des ordres d'arrêt ; « dansant » n'est pas « danse »
        assertEquals(InterpreteurVocal.Type.AUCUNE, type("tars un pas dansant"));
    }
}
