package com.bfr.desktop;

import org.opencv.core.Mat;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;

// Utilitaire : OpenCV manipule des "Mat" (matrices de pixels),
// Swing sait afficher des "BufferedImage". Cette classe fait le pont.
public class MatConverter {

    public static BufferedImage toBufferedImage(Mat mat) {
        // Une image caméra OpenCV est en BGR (3 canaux) ; en niveaux de gris, 1 canal
        int type = (mat.channels() == 1)
                ? BufferedImage.TYPE_BYTE_GRAY
                : BufferedImage.TYPE_3BYTE_BGR;

        BufferedImage image = new BufferedImage(mat.cols(), mat.rows(), type);

        // On récupère le tableau d'octets interne de l'image Java...
        byte[] data = ((DataBufferByte) image.getRaster().getDataBuffer()).getData();

        // ...et on y copie directement les pixels de la Mat (BGR des deux côtés, donc pas de conversion)
        mat.get(0, 0, data);

        return image;
    }
}