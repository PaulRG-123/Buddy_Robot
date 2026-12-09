package com.bfr.desktop;

import com.bfr.core.PersonBox;

import org.opencv.core.Mat;
import java.util.List;

/**
 * Contrat d'un détecteur de personnes.
 * Le reste du programme (suivi, mouvements de Buddy...) ne dépend que de
 * cette interface : on pourra donc changer d'implémentation sans rien casser.
 */
public interface PersonDetector {

    /**
     * @param frame image de la caméra, au format BGR (le format par défaut d'OpenCV)
     * @return la liste des personnes détectées (vide s'il n'y en a aucune)
     */
    List<PersonBox> detect(Mat frame);
}