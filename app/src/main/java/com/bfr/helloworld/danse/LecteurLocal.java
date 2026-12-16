package com.bfr.helloworld.danse;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

import com.bfr.core.danse.LecteurMusique;
import com.bfr.core.danse.Morceau;

import java.io.File;
import java.io.IOException;

/**
 * Joue un MP3 déjà présent sur le robot (musiques de danse de BuddyOS).
 * Dossier supposé : /storage/emulated/0/Music, à vérifier avec
 * « adb shell ls /sdcard/Music ». Exige la permission READ_EXTERNAL_STORAGE.
 */
public class LecteurLocal implements LecteurMusique {

    public static final String DOSSIER = "/storage/emulated/0/Music";

    private final Handler principal = new Handler(Looper.getMainLooper());
    private MediaPlayer lecteur;

    @Override
    public void jouer(Morceau morceau, Ecouteur ecouteur) {
        principal.post(() -> {
            liberer();
            File fichier = new File(DOSSIER, morceau.reference());
            if (!fichier.canRead()) {
                ecouteur.erreur("fichier illisible : " + fichier + " (permission de stockage ?)");
                return;
            }
            MediaPlayer mp = new MediaPlayer();
            lecteur = mp;
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            mp.setOnPreparedListener(p -> {
                p.start();
                ecouteur.enLecture();
            });
            mp.setOnCompletionListener(p -> ecouteur.termine());
            mp.setOnErrorListener((p, quoi, detail) -> {
                ecouteur.erreur("MediaPlayer " + quoi + "/" + detail);
                return true;
            });
            try {
                mp.setDataSource(fichier.getAbsolutePath());
                mp.prepareAsync();
            } catch (IOException | RuntimeException e) {
                ecouteur.erreur("lecture impossible : " + e.getMessage());
            }
        });
    }

    @Override
    public void arreter() {
        principal.post(this::liberer);
    }

    private void liberer() {
        if (lecteur == null) {
            return;
        }
        try {
            lecteur.stop();
        } catch (IllegalStateException ignore) {
            // pas encore démarré : rien à arrêter
        }
        lecteur.release();
        lecteur = null;
    }
}
