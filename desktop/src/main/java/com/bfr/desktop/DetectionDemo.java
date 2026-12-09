package com.bfr.desktop;

import com.bfr.core.PersonBox;
import com.bfr.core.PersonTracker;
import com.bfr.core.Robot;

import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.highgui.HighGui;
import org.opencv.imgproc.Imgproc;
import org.opencv.videoio.VideoCapture;

import java.util.List;

/**
 * Teste la détection de personnes sur le flux de la webcam du PC.
 * Appuyez sur Echap dans la fenêtre pour quitter.
 */
public class DetectionDemo {

    public static void main(String[] args) throws Exception {
        // Extrait la DLL native d'OpenCV contenue dans le jar (org.openpnp) puis la charge
        nu.pattern.OpenCV.loadLocally();

        VideoCapture camera = new VideoCapture(0); // 0 = première webcam
        if (!camera.isOpened()) {
            System.err.println("Impossible d'ouvrir la caméra");
            return;
        }

        // try-with-resources : le détecteur est fermé proprement à la fin
        try (OnnxYoloPersonDetector detector =
                     new OnnxYoloPersonDetector("models/yolov8n.onnx", 0.4f, 0.5f)) {

            Robot robot = new ConsoleRobot();
            PersonTracker tracker = new PersonTracker(robot);
            Mat frame = new Mat();
            while (camera.read(frame)) {

                long start = System.currentTimeMillis();
                List<PersonBox> persons = detector.detect(frame);
                tracker.update(persons, frame.cols());
                long elapsed = System.currentTimeMillis() - start;

                // On dessine un rectangle vert autour de chaque personne
                for (PersonBox p : persons) {
                    Imgproc.rectangle(frame,
                            new Point(p.x1, p.y1), new Point(p.x2, p.y2),
                            new Scalar(0, 255, 0), 2);
                    Imgproc.putText(frame,
                            String.format("personne %.0f%%", p.confidence * 100),
                            new Point(p.x1, Math.max(15, p.y1 - 5)),
                            Imgproc.FONT_HERSHEY_SIMPLEX, 0.6, new Scalar(0, 255, 0), 2);
                }

                // Temps de détection : ce chiffre sera précieux pour comparer avec le robot
                Imgproc.putText(frame, elapsed + " ms", new Point(10, 25),
                        Imgproc.FONT_HERSHEY_SIMPLEX, 0.7, new Scalar(0, 0, 255), 2);

                HighGui.imshow("Détection de personnes", frame);
                if (HighGui.waitKey(1) == 27) break; // 27 = touche Echap
            }
        }

        camera.release();
        HighGui.destroyAllWindows();
        System.exit(0);
    }
}