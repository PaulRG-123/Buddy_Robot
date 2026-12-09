package com.bfr.helloworld;

import android.os.RemoteException;
import android.util.Log;

import com.bfr.buddy.usb.shared.IUsbCommadRsp;
import com.bfr.buddysdk.BuddySDK;
import com.bfr.core.Robot;

/**
 * Implémentation "vraie" de l'interface Robot : elle traduit les ordres
 * de notre logique (core) en appels au SDK Buddy.
 * C'est la contrepartie de ConsoleRobot sur PC.
 */
public class BuddyRobot implements Robot {

    private static final String TAG = "BuddyRobot";

    // Vitesse de rotation en degrés/seconde : volontairement lente au début,
    // pour ne pas surprendre les gens autour du robot.
    private static final float ROTATION_SPEED = 30f;

    // Multiplicateur pour inverser le sens si besoin (1 ou -1).
    // À CALIBRER avec le vrai robot : si Buddy tourne du mauvais côté, passer à -1.
    private static final float TURN_SIGN = 1f;

    // Rotations plus petites que ça : ignorées (évite les micro-mouvements)
    private static final float MIN_ANGLE = 2f;

    // Délai max (ms) avant d'autoriser un nouvel ordre si la fin de rotation
    // n'est jamais signalée (sécurité contre un blocage).
    private static final long ORDER_TIMEOUT_MS = 3000;

    // Vrai tant qu'une rotation est en cours. "volatile" car modifié depuis
    // un autre thread (le callback du SDK) que celui qui l'utilise.
    private volatile boolean rotating = false;
    private volatile long rotatingSince = 0;

    /** À appeler dans onSDKReady() : les roues doivent être activées avant de bouger. */
    public void enableWheels() {
        BuddySDK.USB.enableWheels(1, 1, new IUsbCommadRsp.Stub() {
            @Override
            public void onSuccess(String s) throws RemoteException {
                Log.i(TAG, "Roues activées");
            }

            @Override
            public void onFailed(String s) throws RemoteException {
                Log.e(TAG, "Activation des roues échouée : " + s);
            }
        });
    }

    /** À appeler dans onStop()/onDestroy() : coupe les roues proprement. */
    public void disableWheels() {
        BuddySDK.USB.enableWheels(0, 0, new IUsbCommadRsp.Stub() {
            @Override public void onSuccess(String s) throws RemoteException { }
            @Override public void onFailed(String s) throws RemoteException {
                Log.e(TAG, "Désactivation des roues échouée : " + s);
            }
        });
    }

    @Override
    public void say(String text) {
        BuddySDK.Speech.startSpeaking(text);
    }

    @Override
    public void turnBody(float degrees) {
        if (Math.abs(degrees) < MIN_ANGLE) return;

        // On envoie plusieurs images par seconde : sans cette protection, les ordres
        // de rotation s'empileraient. On en laisse un seul à la fois.
        long now = System.currentTimeMillis();
        if (rotating && (now - rotatingSince) < ORDER_TIMEOUT_MS) return;

        rotating = true;
        rotatingSince = now;

        BuddySDK.USB.rotateBuddy(ROTATION_SPEED, TURN_SIGN * degrees, new IUsbCommadRsp.Stub() {
            @Override
            public void onSuccess(String s) throws RemoteException {
                rotating = false; // prêt pour un nouvel ordre
            }

            @Override
            public void onFailed(String s) throws RemoteException {
                rotating = false;
                Log.e(TAG, "Rotation échouée : " + s);
            }
        });
    }
}