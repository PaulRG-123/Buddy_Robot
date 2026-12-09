package com.bfr.desktop;

import com.bfr.core.PersonBox;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Détecteur de personnes basé sur YOLOv8n au format ONNX.
 *
 * Étapes d'une détection :
 *   1. PRÉTRAITEMENT : on met l'image au format attendu par le modèle
 *      (640x640, RGB, valeurs entre 0 et 1, ordre canal-hauteur-largeur).
 *   2. INFÉRENCE : ONNX Runtime fait tourner le réseau de neurones.
 *   3. POST-TRAITEMENT : on lit la sortie, on garde les personnes sûres
 *      à plus de X %, on supprime les doublons (NMS) et on remet les
 *      coordonnées à l'échelle de l'image d'origine.
 */
public class OnnxYoloPersonDetector implements PersonDetector, AutoCloseable {

    // Taille d'entrée du modèle (on a exporté avec imgsz=640)
    private static final int INPUT_SIZE = 640;

    // Sortie de YOLOv8 : 84 lignes x 8400 colonnes.
    //  - lignes 0 à 3 : centre x, centre y, largeur, hauteur de la boîte
    //  - lignes 4 à 83 : score de chacune des 80 classes COCO
    //  - colonnes : 8400 boîtes candidates
    private static final int NB_CANDIDATES = 8400;

    // Dans COCO, la classe 0 est "person"
    private static final int PERSON_CLASS = 0;

    private final OrtEnvironment env;
    private final OrtSession session;
    private final String inputName;

    private final float confThreshold; // en dessous, on ignore la détection
    private final float nmsThreshold;  // seuil de chevauchement pour supprimer les doublons

    /**
     * Constructeur PC : charge le modèle depuis un chemin de fichier.
     * @param modelPath     chemin du fichier yolov8n.onnx
     * @param confThreshold seuil de confiance (conseillé : 0.4)
     * @param nmsThreshold  seuil de chevauchement IoU (conseillé : 0.5)
     */
    public OnnxYoloPersonDetector(String modelPath, float confThreshold, float nmsThreshold)
            throws OrtException {
        this.confThreshold = confThreshold;
        this.nmsThreshold = nmsThreshold;

        // L'environnement ONNX Runtime (un seul par application)
        this.env = OrtEnvironment.getEnvironment();
        // On charge le modèle depuis le disque
        this.session = env.createSession(modelPath, new OrtSession.SessionOptions());
        // On récupère le nom de l'entrée du modèle (souvent "images")
        this.inputName = session.getInputNames().iterator().next();
    }



    // Constructeur alternatif : sur Android, le modèle est lu depuis les assets
    // sous forme de tableau d'octets, pas depuis un chemin de fichier.
    public OnnxYoloPersonDetector(byte[] modelBytes, float confThreshold, float nmsThreshold)
            throws OrtException {
        this.confThreshold = confThreshold;
        this.nmsThreshold = nmsThreshold;
        this.env = OrtEnvironment.getEnvironment();
        this.session = env.createSession(modelBytes, new OrtSession.SessionOptions());
        this.inputName = session.getInputNames().iterator().next();
    }

    @Override
    public List<PersonBox> detect(Mat frame) {
        try {
            // ---------- 1. PRÉTRAITEMENT ----------
            int origW = frame.cols();
            int origH = frame.rows();

            // "Letterbox" : on redimensionne en gardant les proportions,
            // puis on complète avec du gris pour obtenir un carré 640x640.
            // Sans cela, l'image serait déformée et la détection moins fiable.
            float scale = Math.min((float) INPUT_SIZE / origW, (float) INPUT_SIZE / origH);
            int newW = Math.round(origW * scale);
            int newH = Math.round(origH * scale);
            int padX = (INPUT_SIZE - newW) / 2; // marge à gauche/droite
            int padY = (INPUT_SIZE - newH) / 2; // marge en haut/bas

            Mat resized = new Mat();
            Imgproc.resize(frame, resized, new Size(newW, newH));

            Mat padded = new Mat();
            Core.copyMakeBorder(resized, padded,
                    padY, INPUT_SIZE - newH - padY,
                    padX, INPUT_SIZE - newW - padX,
                    Core.BORDER_CONSTANT, new Scalar(114, 114, 114));

            // OpenCV travaille en BGR, YOLO attend du RGB
            Imgproc.cvtColor(padded, padded, Imgproc.COLOR_BGR2RGB);

            // On copie les pixels dans un tableau d'octets...
            byte[] pixels = new byte[INPUT_SIZE * INPUT_SIZE * 3];
            padded.get(0, 0, pixels);

            // ...puis on les range au format CHW (canal, hauteur, largeur)
            // en normalisant chaque valeur de 0-255 vers 0-1.
            float[] input = new float[3 * INPUT_SIZE * INPUT_SIZE];
            int planeSize = INPUT_SIZE * INPUT_SIZE;
            for (int i = 0; i < planeSize; i++) {
                input[i]                 = (pixels[i * 3]     & 0xFF) / 255f; // rouge
                input[planeSize + i]     = (pixels[i * 3 + 1] & 0xFF) / 255f; // vert
                input[2 * planeSize + i] = (pixels[i * 3 + 2] & 0xFF) / 255f; // bleu
            }

            // On libère la mémoire native des Mat (OpenCV ne le fait pas tout seul)
            resized.release();
            padded.release();

            // ---------- 2. INFÉRENCE ----------
            long[] shape = {1, 3, INPUT_SIZE, INPUT_SIZE};
            try (OnnxTensor tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(input), shape);
                 // Avant : session.run(Map.of(inputName, tensor)) / Le projet necessite des methodes plus anciennes
                 OrtSession.Result result = session.run(Collections.singletonMap(inputName, tensor))) {

                // La sortie a la forme [1][84][8400]
                float[][][] output = (float[][][]) result.get(0).getValue();
                float[][] data = output[0];

                // ---------- 3. POST-TRAITEMENT ----------
                List<PersonBox> candidates = new ArrayList<>();

                for (int i = 0; i < NB_CANDIDATES; i++) {
                    // Score "personne" de la candidate numéro i (ligne 4 + classe 0)
                    float score = data[4 + PERSON_CLASS][i];
                    if (score < confThreshold) continue; // trop incertain, on ignore

                    // Boîte dans le repère 640x640 : centre + taille
                    float cx = data[0][i];
                    float cy = data[1][i];
                    float w  = data[2][i];
                    float h  = data[3][i];

                    // Conversion en coins, puis retour au repère de l'image d'origine
                    // (on enlève la marge grise, puis on annule le redimensionnement)
                    float x1 = ((cx - w / 2f) - padX) / scale;
                    float y1 = ((cy - h / 2f) - padY) / scale;
                    float x2 = ((cx + w / 2f) - padX) / scale;
                    float y2 = ((cy + h / 2f) - padY) / scale;

                    // On s'assure que la boîte reste dans l'image
                    x1 = Math.max(0, Math.min(origW, x1));
                    y1 = Math.max(0, Math.min(origH, y1));
                    x2 = Math.max(0, Math.min(origW, x2));
                    y2 = Math.max(0, Math.min(origH, y2));

                    candidates.add(new PersonBox(x1, y1, x2, y2, score));
                }

                // Une même personne produit souvent plusieurs boîtes : on garde la meilleure
                return nonMaxSuppression(candidates);
            }
        } catch (OrtException e) {
            throw new RuntimeException("Erreur pendant la détection YOLO", e);
        }
    }

    /**
     * NMS (Non-Maximum Suppression) : supprime les boîtes en double.
     * Principe : on trie par confiance décroissante, on garde la meilleure,
     * puis on élimine toutes celles qui la recouvrent trop.
     */
    private List<PersonBox> nonMaxSuppression(List<PersonBox> boxes) {
        // Tri : la plus confiante en premier
        boxes.sort((a, b) -> Float.compare(b.confidence, a.confidence));

        List<PersonBox> kept = new ArrayList<>();
        for (PersonBox candidate : boxes) {
            boolean overlaps = false;
            for (PersonBox k : kept) {
                if (iou(candidate, k) > nmsThreshold) {
                    overlaps = true; // elle recouvre une boîte déjà gardée
                    break;
                }
            }
            if (!overlaps) kept.add(candidate);
        }
        return kept;
    }

    /**
     * IoU (Intersection over Union) : mesure le chevauchement de deux boîtes.
     * 0 = aucun chevauchement, 1 = boîtes identiques.
     */
    private float iou(PersonBox a, PersonBox b) {
        float interW = Math.min(a.x2, b.x2) - Math.max(a.x1, b.x1);
        float interH = Math.min(a.y2, b.y2) - Math.max(a.y1, b.y1);
        if (interW <= 0 || interH <= 0) return 0f; // pas d'intersection

        float inter = interW * interH;
        float areaA = a.width() * a.height();
        float areaB = b.width() * b.height();
        return inter / (areaA + areaB - inter);
    }

    /** Libère les ressources ONNX Runtime à la fin du programme. */
    @Override
    public void close() throws OrtException {
        session.close();
    }
}