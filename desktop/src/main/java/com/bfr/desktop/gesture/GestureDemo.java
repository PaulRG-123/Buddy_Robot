package com.bfr.desktop.gesture;

import com.bfr.core.PersonBox;
import com.bfr.core.PersonTracker;
import com.bfr.core.Robot;
import com.bfr.core.gesture.GestureBox;
import com.bfr.core.gesture.GestureEvent;
import com.bfr.core.gesture.GestureInterpreter;
import com.bfr.desktop.ConsoleRobot;
import com.bfr.desktop.OnnxYoloPersonDetector;

import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.highgui.HighGui;
import org.opencv.imgproc.Imgproc;
import org.opencv.videoio.VideoCapture;

import java.io.File;
import java.util.Optional;

/**
 * Teste la détection de personnes ET la détection de gestes en même temps
 * sur le flux de la webcam du PC.
 * Appuyez sur Echap dans la fenêtre pour quitter.
 */
public class GestureDemo {

    public static void main(String[] args) throws Exception {
        // Extrait la DLL native d'OpenCV contenue dans le jar (org.openpnp) puis la charge
        nu.pattern.OpenCV.loadLocally();

        // Le modèle de gestes doit exister : on prévient clairement s'il manque
        File gestureModel = new File("models/gestures.onnx");
        if (!gestureModel.exists()) {
            System.err.println("Modèle de gestes introuvable : " + gestureModel.getAbsolutePath());
            return;
        }

        VideoCapture camera = new VideoCapture(0); // 0 = première webcam
        if (!camera.isOpened()) {
            System.err.println("Impossible d'ouvrir la caméra");
            return;
        }

        // try-with-resources : les deux détecteurs et le lanceur parallèle
        // sont fermés proprement à la fin
        try (OnnxYoloPersonDetector persons =
                     new OnnxYoloPersonDetector("models/yolov8n.onnx", 0.4f, 0.5f);
             OnnxYoloGestureDetector gestures =
                     new OnnxYoloGestureDetector("models/gestures.onnx");
             ParallelVision vision = new ParallelVision(persons, gestures)) {

            Robot robot = new ConsoleRobot();
            PersonTracker tracker = new PersonTracker(robot);   // suivi des personnes
            GestureInterpreter interpreter = new GestureInterpreter(); // gestes -> ordres
            Mat frame = new Mat();

            while (camera.read(frame)) {

                long start = System.currentTimeMillis();

                // 1. Les deux détections tournent en même temps sur la même image
                ParallelVision.Result result = vision.detect(frame);

                // 2. Les personnes alimentent le suivi, comme dans DetectionDemo
                tracker.update(result.persons, frame.cols());

                // 3. Les mains alimentent l'interpréteur, qui renvoie un ordre
                //    uniquement quand un nouveau geste vient d'être reconnu
                Optional<GestureEvent> event =
                        interpreter.update(result.gestures, System.currentTimeMillis());
                event.ifPresent(GestureDemo::react);

                long elapsed = System.currentTimeMillis() - start;

                // On dessine APRÈS les détections : modifier l'image avant
                // pourrait gêner un détecteur encore en train de la lire.
                // Rectangle vert autour de chaque personne
                for (PersonBox p : result.persons) {
                    Imgproc.rectangle(frame,
                            new Point(p.x1, p.y1), new Point(p.x2, p.y2),
                            new Scalar(0, 255, 0), 2);
                    Imgproc.putText(frame,
                            String.format("personne %.0f%%", p.confidence * 100),
                            new Point(p.x1, Math.max(15, p.y1 - 5)),
                            Imgproc.FONT_HERSHEY_SIMPLEX, 0.6, new Scalar(0, 255, 0), 2);
                }

                // Rectangle orange autour de chaque main, avec le nom du geste
                for (GestureBox g : result.gestures) {
                    Imgproc.rectangle(frame,
                            new Point(g.x1, g.y1), new Point(g.x2, g.y2),
                            new Scalar(0, 140, 255), 2);
                    Imgproc.putText(frame,
                            String.format("%s %.0f%%", g.label, g.confidence * 100),
                            new Point(g.x1, Math.max(15, g.y1 - 5)),
                            Imgproc.FONT_HERSHEY_SIMPLEX, 0.6, new Scalar(0, 140, 255), 2);
                }

                // Temps des deux détections (en parallèle) : à comparer avec le robot
                Imgproc.putText(frame, elapsed + " ms", new Point(10, 25),
                        Imgproc.FONT_HERSHEY_SIMPLEX, 0.7, new Scalar(0, 0, 255), 2);

                HighGui.imshow("Personnes + gestes", frame);
                if (HighGui.waitKey(1) == 27) break; // 27 = touche Echap
            }
        }

        camera.release();
        HighGui.destroyAllWindows();
        System.exit(0);
    }

    /** Pour l'instant on affiche seulement l'ordre ; plus tard on appellera le Robot. */
    private static void react(GestureEvent event) {
        switch (event) {
            case HELLO:  System.out.println(">>> Bonjour !");     break;
            case FOLLOW: System.out.println(">>> Je te suis !");  break;
            case STOP:   System.out.println(">>> Je m'arrête !"); break;
        }
    }
}