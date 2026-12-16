package com.bfr.core.danse;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChoregraphieTest {

    @Test
    public void gestesDansLesLimitesDuMoteurQuelQueSoitLeTempo() {
        for (int bpm : new int[]{40, 60, 90, 120, 160, 300}) {
            for (PasDeDanse p : Choregraphie.generer(bpm, 60_000)) {
                if (p.type() == PasDeDanse.Type.HOCHER) {
                    assertTrue(p + " @" + bpm, p.angle() >= Choregraphie.OUI_MIN && p.angle() <= Choregraphie.OUI_MAX);
                    assertTrue(p + " @" + bpm, p.vitesse() > 0 && p.vitesse() <= Choregraphie.OUI_VITESSE_MAX);
                }
                if (p.type() == PasDeDanse.Type.TOURNER) {
                    assertTrue(p + " @" + bpm, p.angle() >= Choregraphie.NON_MIN && p.angle() <= Choregraphie.NON_MAX);
                    assertTrue(p + " @" + bpm, p.vitesse() > 0 && p.vitesse() <= Choregraphie.NON_VITESSE_MAX);
                }
            }
        }
    }

    @Test
    public void pasDansLOrdreEtDansLaDuree() {
        List<PasDeDanse> pas = Choregraphie.generer(120, 10_000);
        long precedent = 0;
        for (PasDeDanse p : pas) {
            assertTrue(p.instantMs() >= precedent);
            assertTrue(p.instantMs() < 10_000);
            precedent = p.instantMs();
        }
    }

    @Test
    public void calageSurLeTempo() {
        assertEquals(500, Choregraphie.dureeTempsMs(120));
        assertEquals(375, Choregraphie.dureeTempsMs(300));   // borné à 160 bpm
        assertEquals(1000, Choregraphie.dureeTempsMs(10));   // borné à 60 bpm
        // 120 bpm pendant 10 s : 20 temps, donc 20 hochements
        long hochements = Choregraphie.generer(120, 10_000).stream()
                .filter(p -> p.type() == PasDeDanse.Type.HOCHER).count();
        assertEquals(20, hochements);
    }

    @Test
    public void tousLesTypesDeGestesPresents() {
        List<PasDeDanse> pas = Choregraphie.generer(120, 10_000);
        for (PasDeDanse.Type t : PasDeDanse.Type.values()) {
            assertFalse("aucun geste " + t, pas.stream().noneMatch(p -> p.type() == t));
        }
    }
}
