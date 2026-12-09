package com.bfr.desktop;

import nu.pattern.OpenCV;
import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;
import java.awt.Dimension;

// Point d'entrée desktop : affiche en direct l'image de la webcam du PC
public class CameraMain {

    public static void main(String[] args) {
        // 1. Charge la bibliothèque native OpenCV (obligatoire avant toute utilisation d'OpenCV)
        OpenCV.loadLocally();

        // 2. Ouvre la caméra. 0 = première webcam du PC (1 = la deuxième, etc.)
        VideoCapture camera = new VideoCapture(0);
        if (!camera.isOpened()) {
            System.err.println("Impossible d'ouvrir la caméra (déjà utilisée ? autorisations ?)");
            return;
        }

        // 3. Prépare la fenêtre, dimensionnée selon la résolution de la caméra
        int width = (int) camera.get(Videoio.CAP_PROP_FRAME_WIDTH);
        int height = (int) camera.get(Videoio.CAP_PROP_FRAME_HEIGHT);

        JLabel label = new JLabel();                       // le JLabel sert de "écran" pour afficher l'image
        label.setPreferredSize(new Dimension(width, height));

        JFrame window = new JFrame("Buddy - caméra PC");
        window.add(label);
        window.pack();
        // DISPOSE_ON_CLOSE : fermer la fenêtre la détruit, ce qui arrête la boucle ci-dessous
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.setVisible(true);

        // 4. Boucle principale : lire une image, l'afficher, recommencer
        Mat frame = new Mat();                             // la Mat est réutilisée à chaque tour
        while (window.isDisplayable()) {
            if (camera.read(frame)) {                      // read() remplit "frame" avec l'image courante
                Core.flip(frame, frame, 1);                // effet miroir (plus naturel quand on se regarde)
                label.setIcon(new ImageIcon(MatConverter.toBufferedImage(frame)));
            }
        }

        // 5. Libère la caméra proprement à la fermeture
        camera.release();
    }
}