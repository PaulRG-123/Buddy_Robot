package com.bfr.helloworld.danse;

import android.util.Log;

import com.bfr.buddy.speech.shared.ISTTCallback;
import com.bfr.buddy.speech.shared.STTResultsData;
import com.bfr.buddysdk.BuddySDK;
import com.bfr.buddysdk.services.speech.STTTask;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Écoute continue en français avec la reconnaissance hors ligne du SDK (Cerence FreeSpeech).
 * Transmet chaque phrase reconnue ; ne la journalise jamais (données des visiteurs).
 * Une seule écoute à la fois sur le robot : à arrêter quand l'appli passe en arrière-plan.
 */
public class EcouteVocale {

    private static final String TAG = "TarsDanse";

    private final Consumer<String> phrases;
    private STTTask tache;

    public EcouteVocale(Consumer<String> phrases) {
        this.phrases = phrases;
    }

    public void demarrer() {
        if (tache != null) {
            return;
        }
        try {
            tache = BuddySDK.Speech.createCerenceFreeSpeechTask(Locale.FRENCH);
            tache.start(true, new ISTTCallback.Stub() {
                @Override
                public void onSuccess(STTResultsData resultats) {
                    if (resultats != null && resultats.getResults() != null && !resultats.getResults().isEmpty()) {
                        phrases.accept(resultats.getResults().get(0).getUtterance());
                    }
                }

                @Override
                public void onError(String erreur) {
                    Log.w(TAG, "reconnaissance vocale : " + erreur);
                }
            });
            Log.i(TAG, "écoute vocale démarrée");
        } catch (RuntimeException e) {
            tache = null;
            Log.e(TAG, "impossible de démarrer l'écoute vocale", e);
        }
    }

    public void arreter() {
        if (tache == null) {
            return;
        }
        try {
            tache.stop();
        } catch (RuntimeException e) {
            Log.w(TAG, "arrêt de l'écoute vocale", e);
        }
        tache = null;
    }
}
