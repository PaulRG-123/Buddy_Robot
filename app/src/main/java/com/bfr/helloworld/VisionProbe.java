package com.bfr.helloworld;

import android.graphics.Bitmap;
import android.os.RemoteException;
import android.util.Log;

import com.bfr.buddy.vision.shared.Detections;
import com.bfr.buddy.vision.shared.IVisionRsp;
import com.bfr.buddysdk.BuddySDK;

/**
 * Sonde de diagnostic : démarre la caméra du robot et écrit dans Logcat
 * ce que la détection de personnes du SDK renvoie, avec le temps de calcul.
 * Ne commande aucun moteur : sans risque pour les premiers essais.
 */
public class VisionProbe {

    private static final String TAG = "VisionProbe";

    // Pause entre deux détections (ms) : on ne sature pas le processeur du robot
    private static final long PERIOD_MS = 200;

    // "volatile" : modifié par l'activité, lu par le thread de détection
    private volatile boolean running = false;
    private Thread thread;

    // Vrai une fois que la liste des méthodes de Detections a été écrite dans Logcat
    private boolean methodsLogged = false;


    /** À appeler dans onSDKReady() : les services du robot doivent être prêts. */
    public void start() {
        if (running) return; // déjà lancée
        running = true;

        // 1. On démarre la caméra du robot (réponse asynchrone dans le callback)
        BuddySDK.Vision.startCamera(new IVisionRsp.Stub() {
            @Override
            public void onSuccess(String s) throws RemoteException {
                Log.i(TAG, "Caméra démarrée");
            }

            @Override
            public void onFailed(String s) throws RemoteException {
                Log.e(TAG, "Échec du démarrage de la caméra : " + s);
            }
        });

        // 2. Boucle de détection dans un thread À PART :
        // jamais de calcul lourd sur le thread principal, sinon l'écran se fige.
        thread = new Thread(() -> {
            sleep(1500); // laisse le temps à la caméra de démarrer
            boolean frameSizeLogged = false;

            while (running) {
                try {
                    // On note la taille de l'image une seule fois : elle nous servira
                    // pour calculer l'écart entre la personne et le centre de l'image.
                    if (!frameSizeLogged) {
                        Bitmap frame = BuddySDK.Vision.getGrandAngleFrame();
                        if (frame != null) {
                            Log.i(TAG, "Taille de l'image : "
                                    + frame.getWidth() + " x " + frame.getHeight());
                            frameSizeLogged = true;
                        }
                    }

                    // Détection de personnes du SDK, chronométrée
                    long start = System.currentTimeMillis();
                    Detections persons = BuddySDK.Vision.detectPerson();
                    long elapsed = System.currentTimeMillis() - start;

                    int n = persons.getNumOfDetections();
                    Log.i(TAG, n + " personne(s) détectée(s) en " + elapsed + " ms");

                    // Bloc de réflexion : il doit venir APRÈS la ligne ci-dessus,
                    // sinon "persons" n'existe pas encore à cet endroit.
                    if (!methodsLogged) {
                        for (java.lang.reflect.Method m : persons.getClass().getMethods()) {
                            // On ne garde que les "getXxx" : ce sont elles qui donnent les valeurs
                            if (m.getName().startsWith("get")) {
                                Log.i(TAG, "Detections.méthode : " + m.getName()
                                        + " -> " + m.getReturnType().getSimpleName());
                            }
                        }
                        methodsLogged = true;
                    }


                    // Pour chaque personne : score de confiance et position
                    for (int i = 0; i < n; i++) {
                        Log.i(TAG, "  #" + i
                                + " score=" + persons.getScore()[i]
                                + " left=" + persons.getLeftPos()[i]
                                + " top=" + persons.getTopPos()[i]);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Erreur pendant la détection", e);
                }
                sleep(PERIOD_MS);
            }
        });
        thread.start();
    }

    /** À appeler dans onStop() : arrête la boucle et libère la caméra. */
    public void stop() {
        running = false;
        BuddySDK.Vision.stopCamera(new IVisionRsp.Stub() {
            @Override public void onSuccess(String s) throws RemoteException {
                Log.i(TAG, "Caméra arrêtée");
            }
            @Override public void onFailed(String s) throws RemoteException {
                Log.e(TAG, "Échec de l'arrêt de la caméra : " + s);
            }
        });
    }

    // Petite aide pour éviter d'écrire try/catch partout
    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }


}