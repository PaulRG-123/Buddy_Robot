package com.bfr.core.danse;

/**
 * Lecteur de musique : YouTube (lecteur officiel intégré) ou MP3 local.
 * Les rappels de l'écouteur peuvent arriver depuis n'importe quel thread.
 */
public interface LecteurMusique {

    /** Rappels du lecteur. */
    interface Ecouteur {
        /** Le son a réellement commencé : c'est le top départ de la chorégraphie. */
        void enLecture();

        /** Le morceau est fini. */
        void termine();

        /** Lecture impossible (réseau, vidéo non intégrable, fichier absent...). */
        void erreur(String cause);
    }

    void jouer(Morceau morceau, Ecouteur ecouteur);

    /** Arrête la lecture. Sans effet si rien ne joue. */
    void arreter();
}
