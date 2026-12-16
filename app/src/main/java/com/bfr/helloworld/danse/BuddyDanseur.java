package com.bfr.helloworld.danse;

import android.util.Log;

import com.bfr.buddy.ui.shared.FacialEvent;
import com.bfr.buddy.ui.shared.FacialExpression;
import com.bfr.buddy.usb.shared.IUsbCommadRsp;
import com.bfr.buddysdk.BuddySDK;
import com.bfr.core.danse.DanseurRobot;

/**
 * Traduit les gestes de la chorégraphie en appels au SDK Buddy 2.4.4 : tête, LEDs, visage.
 * Aucun appel aux roues.
 * <p>
 * À vérifier sur le robot : le guide indique « vitesse > 0 = vers le haut / vers la droite » ;
 * le signe est donc déduit de la position actuelle de la tête. Si la tête part du mauvais côté,
 * inverser SIGNE_OUI ou SIGNE_NON.
 */
public class BuddyDanseur implements DanseurRobot {

    private static final String TAG = "TarsDanse";
    private static final float SIGNE_OUI = 1f;
    private static final float SIGNE_NON = 1f;

    private final IUsbCommadRsp reponse = new IUsbCommadRsp.Stub() {
        @Override
        public void onSuccess(String s) {
        }

        @Override
        public void onFailed(String s) {
            Log.w(TAG, "commande refusée par le robot : " + s);
        }
    };

    @Override
    public void preparer() {
        // Versions booléennes : les versions (int) sont dépréciées dans le SDK 2.4.4
        BuddySDK.USB.enableYesMove(true, reponse);
        BuddySDK.USB.enableNoMove(true, reponse);
    }

    @Override
    public void hocherTete(float angle, float vitesse) {
        float sens = angle >= BuddySDK.Actuators.getYesPosition() ? 1f : -1f;
        BuddySDK.USB.buddySayYes(SIGNE_OUI * sens * vitesse, angle, reponse);
    }

    @Override
    public void tournerTete(float angle, float vitesse) {
        float sens = angle >= BuddySDK.Actuators.getNoPosition() ? 1f : -1f;
        BuddySDK.USB.buddySayNo(SIGNE_NON * sens * vitesse, angle, reponse);
    }

    @Override
    public void couleurLeds(String couleur) {
        BuddySDK.USB.updateAllLed(couleur, reponse);
    }

    @Override
    public void animerVisage(String evenement) {
        try {
            BuddySDK.UI.playFacialEvent(FacialEvent.valueOf(evenement));
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "animation de visage inconnue : " + evenement);
        }
    }

    @Override
    public void finDeDanse() {
        hocherTete(0f, 20f);
        tournerTete(0f, 40f);
        BuddySDK.USB.stopAllLed(reponse);
        BuddySDK.UI.setMood(FacialExpression.NEUTRAL);
    }
}
