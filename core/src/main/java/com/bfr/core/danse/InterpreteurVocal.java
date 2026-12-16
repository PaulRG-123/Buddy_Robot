package com.bfr.core.danse;

/**
 * Traduit une phrase reconnue par la reconnaissance vocale en intention :
 * danser (avec un morceau éventuel), arrêter, ou rien.
 * <ul>
 *   <li>« arrête », « stop »... est toujours écouté, même sans le nom du robot : arrêter ne doit jamais être difficile ;</li>
 *   <li>pour danser, il faut aussi dire le nom (« TARS » ou « Buddy ») : une conversation à côté
 *       qui contient le mot « danse » ne déclenche rien.</li>
 * </ul>
 */
public final class InterpreteurVocal {

    public enum Type { DANSER, ARRETER, AUCUNE }

    /** Résultat de l'analyse. Le morceau est null si la phrase n'en désigne aucun. */
    public static final class Intention {
        private final Type type;
        private final Morceau morceau;

        Intention(Type type, Morceau morceau) {
            this.type = type;
            this.morceau = morceau;
        }

        public Type type() { return type; }
        public Morceau morceau() { return morceau; }
    }

    private static final String[] MOTS_NOM = {"tars", "buddy"};
    private static final String[] MOTS_ARRET = {"stop", "arrete", "arretes", "arreter", "arretez", "silence", "coupe", "ca suffit"};
    private static final String[] MOTS_DANSE = {"danse", "danses", "danser", "dansez", "dansons", "musique", "mets du son", "joue"};

    private final CatalogueMusique catalogue;
    private final boolean exigerNom;

    public InterpreteurVocal(CatalogueMusique catalogue) {
        this(catalogue, true);
    }

    /** @param exigerNom false pour accepter « danse » sans le nom du robot (tests en salle calme) */
    public InterpreteurVocal(CatalogueMusique catalogue, boolean exigerNom) {
        this.catalogue = catalogue;
        this.exigerNom = exigerNom;
    }

    public Intention analyser(String phrase) {
        String p = Textes.normaliser(phrase);
        if (p.isEmpty()) {
            return new Intention(Type.AUCUNE, null);
        }
        if (contientUn(p, MOTS_ARRET)) {
            return new Intention(Type.ARRETER, null);
        }
        if (contientUn(p, MOTS_DANSE) && (!exigerNom || contientUn(p, MOTS_NOM))) {
            return new Intention(Type.DANSER, catalogue.trouver(p));
        }
        return new Intention(Type.AUCUNE, null);
    }

    private static boolean contientUn(String phrase, String[] mots) {
        for (String m : mots) {
            if (Textes.contient(phrase, m)) {
                return true;
            }
        }
        return false;
    }
}
