package com.bfr.helloworld;

import android.os.Bundle; //conteneur Android qui transporte l’état de l’activité (utilisé dans onCreate)
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;

import com.bfr.buddy.usb.shared.IUsbCommadRsp;
import com.bfr.helloworld.R; //classe générée par Android, qui donne accès aux ressources du projet
import com.bfr.buddysdk.BuddyActivity; //classe de base fournie par le SDK
import com.bfr.buddysdk.BuddySDK; //point d’entrée pour piloter le robot

public class MainActivity extends BuddyActivity {

    // Attributs de la classe
    private BuddyRobot robot;
    private TrackingLoop loop;




    @Override //démarrage Android classique (création de l'interface)
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);


    }

    // Will be called once all BFR services are initialized.
    @Override
    public void onSDKReady() {

        // transfer the touch information to BuddyCore in the background
        BuddySDK.UI.setViewAsFace(findViewById(R.id.view_face));

        // set the button click listener
        findViewById(R.id.buttonHello).setOnClickListener(view -> BuddySDK.Speech.startSpeaking("Hello"));

        // Dans onSDKReady(), à la place de probe.start()
        robot = new BuddyRobot();
        robot.enableWheels();      // les roues doivent être activées avant de bouger
        loop = new TrackingLoop(robot);
        // loop.start();

        // 3 s de délai : les roues ont le temps de s'activer (même délai que le test qui a marché)
        new Handler(Looper.getMainLooper()).postDelayed(() -> loop.start(), 3000);


    }

    // Nouvelle méthode : coupe la caméra quand l'appli quitte l'écran
    @Override
    protected void onStop() {
        super.onStop();
        if (loop != null) loop.stop();
        if (robot != null) {
            robot.stopMotors();
            robot.disableWheels();
        }
    }

}