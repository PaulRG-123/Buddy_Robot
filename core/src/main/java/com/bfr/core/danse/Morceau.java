package com.bfr.core.danse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Un morceau jouable : une vidéo YouTube (lue par le lecteur officiel, visible à l'écran)
 * ou un fichier MP3 présent sur le robot. Le tempo (bpm) cale la chorégraphie.
 */
public final class Morceau {

    public enum Source { YOUTUBE, LOCAL }

    private final String titre;
    private final Source source;
    private final String reference;
    private final int bpm;
    private final List<String> motsCles;

    /**
     * @param reference identifiant de vidéo YouTube (11 caractères) ou nom de fichier MP3
     * @param bpm       tempo en battements par minute (à mesurer pour chaque morceau)
     * @param motsCles  mots qui permettent de le demander à la voix, ex. "daft punk"
     */
    public Morceau(String titre, Source source, String reference, int bpm, String... motsCles) {
        this.titre = titre;
        this.source = source;
        this.reference = reference;
        this.bpm = bpm;
        List<String> mots = new ArrayList<>();
        for (String m : motsCles) {
            String n = Textes.normaliser(m);
            if (!n.isEmpty()) {
                mots.add(n);
            }
        }
        this.motsCles = Collections.unmodifiableList(mots);
    }

    public String titre() { return titre; }
    public Source source() { return source; }
    public String reference() { return reference; }
    public int bpm() { return bpm; }
    public List<String> motsCles() { return motsCles; }

    @Override
    public String toString() {
        return titre + " (" + source + ", " + bpm + " bpm)";
    }
}
