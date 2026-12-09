package com.bfr.desktop.gesture;

import com.bfr.core.gesture.GestureBox;
import org.opencv.core.Mat;
import java.util.List;

/** Contrat d'un détecteur de gestes, comme PersonDetector pour les personnes. */
public interface GestureDetector {
    /**
     * @param frame image BGR de la caméra. Ne doit JAMAIS être modifiée ici :
     *              elle est lue en même temps par le détecteur de personnes.
     */
    List<GestureBox> detect(Mat frame);
}