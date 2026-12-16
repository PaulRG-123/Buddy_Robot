package com.bfr.helloworld;

import android.util.Log;

import com.bfr.buddy.vision.shared.Detections;
import com.bfr.buddysdk.BuddySDK;
import com.bfr.core.PersonBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Détecteur de personnes basé sur le SDK de Buddy (BuddySDK.Vision.detectPerson).
 * Il convertit le résultat du SDK en liste de PersonBox, le même format que
 * celui de ton détecteur YOLO sur PC : le reste du code n'a pas à savoir d'où
 * viennent les détections.
 */
public class SdkPersonDetector {

    private static final String TAG = "SdkPersonDetector";

    // Taille de l'image de la caméra (relevée dans Logcat : 1024 x 768)
    public static final int FRAME_WIDTH = 1024;
    public static final int FRAME_HEIGHT = 768;

    // Score minimum pour accepter une détection (0 à 1)
    private static final float MIN_SCORE = 0.5f;

    // Pour ne logger qu'une fois le format des valeurs reçues
    private boolean formatLogged = false;

    /** Renvoie les personnes vues, la plus sûre en premier. Liste vide si personne. */
    public List<PersonBox> detect() {
        List<PersonBox> result = new ArrayList<>();

        Detections d = BuddySDK.Vision.detectPerson();
        int n = d.getNumOfDetections();

        // Les tableaux du SDK : un élément par personne détectée
        float[] left = d.getLeftPos();
        float[] right = d.getRightPos();
        float[] top = d.getTopPos();
        float[] bottom = d.getBottomPos();
        float[] score = d.getScore();

        for (int i = 0; i < n; i++) {
            if (score[i] < MIN_SCORE) continue; // trop incertain

            // D'après nos essais, les positions sont entre 0 et 1 (fraction de l'image).
            // On les convertit en pixels pour retrouver le même repère que sur PC.
            float x1 = left[i] * FRAME_WIDTH;
            float x2 = right[i] * FRAME_WIDTH;
            float y1 = top[i] * FRAME_HEIGHT;
            float y2 = bottom[i] * FRAME_HEIGHT;

            // Une seule fois : on écrit les valeurs brutes pour vérifier l'hypothèse ci-dessus
            if (!formatLogged) {
                Log.i(TAG, "Valeurs brutes : left=" + left[i] + " right=" + right[i]
                        + " top=" + top[i] + " bottom=" + bottom[i]);
                formatLogged = true;
            }

            result.add(new PersonBox(x1, y1, x2, y2, score[i]));
        }

        // PersonTracker prend la première de la liste : on met la plus confiante devant
        result.sort((a, b) -> Float.compare(b.confidence, a.confidence));
        return result;
    }
}