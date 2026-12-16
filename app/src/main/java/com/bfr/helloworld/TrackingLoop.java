package com.bfr.helloworld;

import android.os.RemoteException;
import android.util.Log;

import com.bfr.buddy.vision.shared.IVisionRsp;
import com.bfr.buddysdk.BuddySDK;
import com.bfr.core.PersonBox;
import com.bfr.core.PersonTracker;
import com.bfr.core.Robot;

import java.util.List;

/**
 * Boucle principale : regarde, décide, tourne.
 * Elle tourne dans un thread à part pour ne pas figer l'écran.
 */
public class TrackingLoop {

    private static final String TAG = "TrackingLoop";

    // Pause entre deux cycles (ms)
    private static final long PERIOD_MS = 100;

    // Pause après une rotation (ms) : l'image est floue et décalée tant que le
    // robot bouge, on attend qu'elle se stabilise avant de re-détecter.
    private static final long SETTLE_MS = 400;

    private final BuddyRobot robot;
    private final PersonTracker tracker;
    private final SdkPersonDetector detector = new SdkPersonDetector();

    private volatile boolean running = false;

    public TrackingLoop(BuddyRobot robot) {
        this.robot = robot;
        // PersonTracker (dans core) ne connaît que l'interface Robot
        this.tracker = new PersonTracker((Robot) robot);
    }

    public void start() {
        if (running) return;
        running = true;

        BuddySDK.Vision.startCamera(new IVisionRsp.Stub() {
            @Override public void onSuccess(String s) throws RemoteException {
                Log.i(TAG, "Caméra démarrée");
            }
            @Override public void onFailed(String s) throws RemoteException {
                Log.e(TAG, "Caméra : échec " + s);
            }
        });

        new Thread(() -> {
            sleep(1500); // temps de démarrage de la caméra

            while (running) {
                try {
                    // Pendant une rotation, on ne regarde pas : l'image n'est pas fiable
                    if (robot.isRotating()) {
                        sleep(PERIOD_MS);
                        continue;
                    }

                    List<PersonBox> persons = detector.detect();

                    // Le tracker décide s'il faut tourner (et de combien)
                    tracker.update(persons, SdkPersonDetector.FRAME_WIDTH);

                    // Si un ordre vient d'être envoyé, on laisse l'image se stabiliser
                    if (robot.isRotating()) sleep(SETTLE_MS);

                } catch (Exception e) {
                    Log.e(TAG, "Erreur dans la boucle", e);
                }
                sleep(PERIOD_MS);
            }
        }).start();
    }

    /** Arrête la boucle, la caméra et les moteurs. */
    public void stop() {
        running = false;
        BuddySDK.Vision.stopCamera(new IVisionRsp.Stub() {
            @Override public void onSuccess(String s) throws RemoteException { }
            @Override public void onFailed(String s) throws RemoteException { }
        });
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}