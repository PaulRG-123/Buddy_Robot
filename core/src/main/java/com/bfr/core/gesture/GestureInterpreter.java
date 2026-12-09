package com.bfr.core.gesture;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * Transforme les détections image par image en ORDRES (HELLO, FOLLOW, STOP).
 *
 *  - FOLLOW : index levé vu de façon stable pendant ~0,6 s
 *  - STOP   : main ouverte IMMOBILE pendant ~0,5 s
 *  - HELLO  : main ouverte qui va et vient (au moins 3 changements de sens) en ~1,2 s
 *
 * L'interpréteur ne regarde jamais l'image : il ne reçoit que les boîtes du détecteur.
 * Il est donc identique sur desktop et sur le robot.
 */
public class GestureInterpreter {

    // --- Réglages (à ajuster en testant avec votre caméra) ---
    private static final long WINDOW_MS = 1200;        // mémoire totale
    private static final long FOLLOW_MS = 600;         // durée d'observation pour FOLLOW
    private static final long STOP_MS = 500;           // durée d'observation pour STOP
    private static final long RESET_MS = 1500;         // sans main pendant ce temps : on "oublie"
    private static final float MIN_RATIO = 0.7f;       // part d'images devant confirmer le geste
    private static final int MIN_FRAMES = 3;           // minimum d'images pour décider
    private static final float STILL_FACTOR = 0.5f;    // main "immobile" si bouge < 50% de sa largeur
    private static final float WAVE_STEP_FACTOR = 0.15f; // un va-et-vient compte si > 15% de la largeur
    private static final int WAVE_MIN_CHANGES = 3;     // nombre de changements de sens pour "bonjour"

    /** Ce que l'on retient d'une image : quel geste, où, de quelle taille. */
    private static class Observation {
        final long time;
        final GestureType type; // null = aucune main utile dans cette image
        final float centerX;
        final float width;

        Observation(long time, GestureType type, float centerX, float width) {
            this.time = time;
            this.type = type;
            this.centerX = centerX;
            this.width = width;
        }
    }

    private final Deque<Observation> history = new ArrayDeque<>();
    private GestureEvent lastEvent = null; // dernier ordre émis (pour ne pas le répéter en boucle)
    private long lastHandSeen = 0;         // dernier instant où une main utile était visible

    /**
     * À appeler à CHAQUE image.
     *
     * @return un ordre si un nouveau geste vient d'être reconnu, sinon vide
     */
    public Optional<GestureEvent> update(List<GestureBox> boxes, long nowMs) {
        // 1. On retient la main utile la plus sûre (PALM ou ONE_FINGER) de cette image
        GestureBox best = null;
        for (GestureBox b : boxes) {
            if (b.type == GestureType.OTHER) continue;
            if (best == null || b.confidence > best.confidence) best = b;
        }
        if (best != null) {
            history.addLast(new Observation(nowMs, best.type, best.centerX(), best.width()));
            lastHandSeen = nowMs;
        } else {
            history.addLast(new Observation(nowMs, null, 0, 0));
        }

        // 2. On oublie les observations trop anciennes
        while (!history.isEmpty() && nowMs - history.peekFirst().time > WINDOW_MS) {
            history.removeFirst();
        }

        // 3. Plus de main depuis un moment : le prochain geste pourra redéclencher un ordre
        if (nowMs - lastHandSeen > RESET_MS) {
            lastEvent = null;
        }

        // 4. Quel ordre ressort de l'historique ?
        GestureEvent candidate = evaluate(nowMs);
        if (candidate != null && candidate != lastEvent) {
            lastEvent = candidate;
            return Optional.of(candidate);
        }
        return Optional.empty();
    }

    /** Examine l'historique récent. L'ordre des tests compte : HELLO avant STOP (voir plus bas). */
    private GestureEvent evaluate(long nowMs) {
        // HELLO d'abord : une main qui s'agite ne doit pas être prise pour un STOP
        if (isWaving(nowMs)) return GestureEvent.HELLO;
        if (isStillPalm(nowMs)) return GestureEvent.STOP;
        if (isPointing(nowMs)) return GestureEvent.FOLLOW;
        return null;
    }

    /** Observations des dernières "durationMs" millisecondes. */
    private List<Observation> recent(long nowMs, long durationMs) {
        List<Observation> out = new ArrayList<>();
        for (Observation o : history) {
            if (nowMs - o.time <= durationMs) out.add(o);
        }
        return out;
    }

    /** Part des observations qui montrent le geste "type". */
    private float ratio(List<Observation> obs, GestureType type) {
        if (obs.isEmpty()) return 0f;
        int count = 0;
        for (Observation o : obs) if (o.type == type) count++;
        return (float) count / obs.size();
    }

    /** FOLLOW : l'index levé est vu sur la grande majorité des images récentes. */
    private boolean isPointing(long nowMs) {
        List<Observation> obs = recent(nowMs, FOLLOW_MS);
        return obs.size() >= MIN_FRAMES && ratio(obs, GestureType.ONE_FINGER) >= MIN_RATIO;
    }

    /** STOP : main ouverte vue de façon stable ET qui ne bouge presque pas. */
    private boolean isStillPalm(long nowMs) {
        List<Observation> obs = recent(nowMs, STOP_MS);
        if (obs.size() < MIN_FRAMES || ratio(obs, GestureType.PALM) < MIN_RATIO) return false;

        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, widthSum = 0;
        int n = 0;
        for (Observation o : obs) {
            if (o.type != GestureType.PALM) continue;
            minX = Math.min(minX, o.centerX);
            maxX = Math.max(maxX, o.centerX);
            widthSum += o.width;
            n++;
        }
        float avgWidth = widthSum / n;
        return (maxX - minX) < STILL_FACTOR * avgWidth;
    }

    /** HELLO : main ouverte dont l'abscisse fait des allers-retours. */
    private boolean isWaving(long nowMs) {
        List<Float> xs = new ArrayList<>();
        float widthSum = 0;
        for (Observation o : history) {
            if (o.type == GestureType.PALM) {
                xs.add(o.centerX);
                widthSum += o.width;
            }
        }
        if (xs.size() < 5) return false;
        float avgWidth = widthSum / xs.size();
        return countDirectionChanges(xs, WAVE_STEP_FACTOR * avgWidth) >= WAVE_MIN_CHANGES;
    }

    /**
     * Compte les changements de sens (droite->gauche ou gauche->droite).
     * Un mouvement ne compte que s'il dépasse "minStep" : cela filtre le petit tremblement
     * de la détection quand la main est immobile.
     */
    private int countDirectionChanges(List<Float> xs, float minStep) {
        float ref = xs.get(0); // dernier point "extrême" retenu
        int dir = 0;           // 0 = inconnu, 1 = vers la droite, -1 = vers la gauche
        int changes = 0;
        for (int i = 1; i < xs.size(); i++) {
            float x = xs.get(i);
            if (dir <= 0 && x - ref > minStep) {          // départ net vers la droite
                if (dir == -1) changes++;
                dir = 1;
                ref = x;
            } else if (dir >= 0 && ref - x > minStep) {   // départ net vers la gauche
                if (dir == 1) changes++;
                dir = -1;
                ref = x;
            } else if (dir == 1 && x > ref) {             // on continue vers la droite
                ref = x;
            } else if (dir == -1 && x < ref) {            // on continue vers la gauche
                ref = x;
            }
        }
        return changes;
    }
}