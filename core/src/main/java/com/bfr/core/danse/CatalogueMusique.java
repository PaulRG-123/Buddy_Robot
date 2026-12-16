package com.bfr.core.danse;

import java.util.ArrayList;
import java.util.List;

/**
 * Liste des morceaux que Buddy sait jouer. Les vidéos YouTube sont choisies par l'équipe
 * (identifiant + mots-clés) ; les musiques de danse installées par BuddyOS servent de secours
 * quand YouTube est indisponible (pas d'Internet, vidéo non intégrable).
 */
public final class CatalogueMusique {

    private final List<Morceau> morceaux = new ArrayList<>();
    private int prochainLocal;

    /**
     * Les 8 musiques de danse livrées avec BuddyOS 1.5 (dossier Music du robot).
     * Tempo provisoire de 120 bpm : à mesurer morceau par morceau.
     */
    public static CatalogueMusique avecMusiquesBuddyOS() {
        CatalogueMusique c = new CatalogueMusique();
        for (String n : new String[]{"01", "09", "10", "11", "12", "13", "14", "15"}) {
            c.ajouter(new Morceau("Danse BuddyOS " + n, Morceau.Source.LOCAL, "os_dance_" + n + ".mp3", 120));
        }
        return c;
    }

    public synchronized CatalogueMusique ajouter(Morceau morceau) {
        morceaux.add(morceau);
        return this;
    }

    /** Morceau dont un mot-clé apparaît dans la phrase normalisée, ou null. */
    public synchronized Morceau trouver(String phraseNormalisee) {
        for (Morceau m : morceaux) {
            for (String mot : m.motsCles()) {
                if (Textes.contient(phraseNormalisee, mot)) {
                    return m;
                }
            }
        }
        return null;
    }

    /** Morceau joué quand aucun n'est demandé : la première vidéo YouTube, sinon un morceau local. */
    public synchronized Morceau parDefaut() {
        for (Morceau m : morceaux) {
            if (m.source() == Morceau.Source.YOUTUBE) {
                return m;
            }
        }
        return secours();
    }

    /** Morceau local suivant (rotation), ou null s'il n'y en a aucun. */
    public synchronized Morceau secours() {
        List<Morceau> locaux = new ArrayList<>();
        for (Morceau m : morceaux) {
            if (m.source() == Morceau.Source.LOCAL) {
                locaux.add(m);
            }
        }
        if (locaux.isEmpty()) {
            return null;
        }
        Morceau m = locaux.get(prochainLocal % locaux.size());
        prochainLocal++;
        return m;
    }
}
