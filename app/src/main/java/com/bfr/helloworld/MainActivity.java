package com.bfr.helloworld;

import android.os.Bundle; //conteneur Android qui transporte l’état de l’activité (utilisé dans onCreate)

import com.bfr.helloworld.R; //classe générée par Android, qui donne accès aux ressources du projet
import com.bfr.buddysdk.BuddyActivity; //classe de base fournie par le SDK
import com.bfr.buddysdk.BuddySDK; //point d’entrée pour piloter le robot

public class MainActivity extends BuddyActivity {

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
    }

}