package com.bfr.desktop.gesture;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.bfr.core.gesture.GestureBox;

/**
 * Détecteur de gestes : un modèle YOLOv8 exporté en ONNX (sortie [1, 4+nb_classes, 8400]).
 * Même principe que le détecteur de personnes, mais avec les classes de gestes.
 */
public class OnnxYoloGestureDetector implements GestureDetector, AutoCloseable {

    private static final int INPUT_SIZE = 640;          // taille d'image attendue par YOLOv8
    private static final float CONF_THRESHOLD = 0.45f;  // en dessous : détection ignorée
    private static final float IOU_THRESHOLD = 0.45f;   // seuil de chevauchement pour le NMS

    private final OrtEnvironment env;
    private final OrtSession session;
    private final String inputName;
    private final List<String> classNames;

    public OnnxYoloGestureDetector(String modelPath) throws OrtException {
        env = OrtEnvironment.getEnvironment();
        session = env.createSession(modelPath, new OrtSession.SessionOptions());
        inputName = session.getInputNames().iterator().next();
        classNames = readClassNames();
        System.out.println("Gestes connus par le modèle : " + classNames);
    }

    /**
     * Ultralytics enregistre les noms de classes dans le fichier .onnx, sous la forme
     * "{0: 'call', 1: 'dislike', ...}". On les lit pour ne pas les écrire en dur.
     */
    private List<String> readClassNames() throws OrtException {
        Map<String, String> meta = session.getMetadata().getCustomMetadata();
        String raw = meta.get("names");
        if (raw == null) {
            throw new IllegalStateException(
                    "Pas de noms de classes dans le modèle : est-ce bien un export Ultralytics ?");
        }
        TreeMap<Integer, String> sorted = new TreeMap<>();
        Matcher m = Pattern.compile("(\\d+):\\s*['\"]([^'\"]*)['\"]").matcher(raw);
        while (m.find()) {
            sorted.put(Integer.parseInt(m.group(1)), m.group(2));
        }
        return new ArrayList<>(sorted.values());
    }

    @Override
    public List<GestureBox> detect(Mat frame) {
        Mat resized = new Mat();
        Mat canvas = new Mat();
        try {
            // --- 1. Préparation de l'image (letterbox) ---
            // On redimensionne en gardant les proportions, puis on complète avec du gris
            // pour obtenir un carré 640x640 sans déformer les mains.
            int w = frame.cols(), h = frame.rows();
            float scale = Math.min((float) INPUT_SIZE / w, (float) INPUT_SIZE / h);
            int newW = Math.round(w * scale), newH = Math.round(h * scale);
            int padX = (INPUT_SIZE - newW) / 2, padY = (INPUT_SIZE - newH) / 2;

            // resize() écrit dans une NOUVELLE Mat : l'image d'origine reste intacte
            Imgproc.resize(frame, resized, new Size(newW, newH));
            canvas = new Mat(INPUT_SIZE, INPUT_SIZE, CvType.CV_8UC3, new Scalar(114, 114, 114));
            resized.copyTo(canvas.submat(new Rect(padX, padY, newW, newH)));
            Imgproc.cvtColor(canvas, canvas, Imgproc.COLOR_BGR2RGB); // OpenCV = BGR, YOLO = RGB

            // --- 2. Conversion en tableau de floats, format CHW, valeurs entre 0 et 1 ---
            byte[] data = new byte[INPUT_SIZE * INPUT_SIZE * 3];
            canvas.get(0, 0, data);
            int plane = INPUT_SIZE * INPUT_SIZE;
            float[] input = new float[3 * plane];
            for (int i = 0; i < plane; i++) {
                input[i]             = (data[i * 3] & 0xFF) / 255f;     // canal R
                input[plane + i]     = (data[i * 3 + 1] & 0xFF) / 255f; // canal G
                input[2 * plane + i] = (data[i * 3 + 2] & 0xFF) / 255f; // canal B
            }

            // --- 3. Inférence ---
            try (OnnxTensor tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(input),
                    new long[]{1, 3, INPUT_SIZE, INPUT_SIZE});
                 OrtSession.Result result = session.run(Collections.singletonMap(inputName, tensor))) {

                float[][] pred = ((float[][][]) result.get(0).getValue())[0]; // [4+nc][8400]
                return decode(pred, scale, padX, padY, w, h);
            }
        } catch (OrtException e) {
            throw new RuntimeException("Erreur d'inférence (gestes)", e);
        } finally {
            resized.release();
            canvas.release();
        }
    }

    /** Transforme la sortie brute du modèle en liste de mains, puis supprime les doublons (NMS). */
    private List<GestureBox> decode(float[][] pred, float scale, int padX, int padY,
                                    int frameW, int frameH) {
        int numClasses = pred.length - 4;
        int numCandidates = pred[0].length;
        List<GestureBox> candidates = new ArrayList<>();

        for (int i = 0; i < numCandidates; i++) {
            // Meilleure classe pour cette case candidate
            int bestClass = -1;
            float bestScore = 0f;
            for (int c = 0; c < numClasses; c++) {
                float score = pred[4 + c][i];
                if (score > bestScore) {
                    bestScore = score;
                    bestClass = c;
                }
            }
            if (bestScore < CONF_THRESHOLD) continue;

            // Les 4 premières lignes : centre x, centre y, largeur, hauteur (dans le carré 640)
            float cx = pred[0][i], cy = pred[1][i], bw = pred[2][i], bh = pred[3][i];

            // On retire le gris ajouté, puis on divise par l'échelle pour revenir
            // aux coordonnées de l'image caméra d'origine.
            float x1 = (cx - bw / 2f - padX) / scale;
            float y1 = (cy - bh / 2f - padY) / scale;
            float x2 = (cx + bw / 2f - padX) / scale;
            float y2 = (cy + bh / 2f - padY) / scale;

            // On garde la boîte à l'intérieur de l'image
            x1 = Math.max(0, x1);
            y1 = Math.max(0, y1);
            x2 = Math.min(frameW, x2);
            y2 = Math.min(frameH, y2);

            candidates.add(new GestureBox(x1, y1, x2, y2, bestScore, classNames.get(bestClass)));
        }
        return nms(candidates);
    }

    /**
     * Non-Maximum Suppression : une même main génère souvent plusieurs boîtes
     * qui se chevauchent. On garde la plus sûre et on écarte celles qui la recouvrent.
     */
    private List<GestureBox> nms(List<GestureBox> boxes) {
        boxes.sort(Comparator.comparingDouble((GestureBox b) -> b.confidence).reversed());
        List<GestureBox> kept = new ArrayList<>();
        for (GestureBox candidate : boxes) {
            boolean overlaps = false;
            for (GestureBox k : kept) {
                if (iou(candidate, k) > IOU_THRESHOLD) {
                    overlaps = true;
                    break;
                }
            }
            if (!overlaps) kept.add(candidate);
        }
        return kept;
    }

    /** Intersection over Union : 0 = boîtes séparées, 1 = boîtes identiques. */
    private float iou(GestureBox a, GestureBox b) {
        float ix1 = Math.max(a.x1, b.x1), iy1 = Math.max(a.y1, b.y1);
        float ix2 = Math.min(a.x2, b.x2), iy2 = Math.min(a.y2, b.y2);
        float inter = Math.max(0, ix2 - ix1) * Math.max(0, iy2 - iy1);
        float union = a.width() * a.height() + b.width() * b.height() - inter;
        return union <= 0 ? 0 : inter / union;
    }

    @Override
    public void close() throws OrtException {
        session.close();
    }
}