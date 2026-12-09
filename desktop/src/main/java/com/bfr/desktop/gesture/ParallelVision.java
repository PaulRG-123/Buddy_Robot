package com.bfr.desktop.gesture;

import com.bfr.core.PersonBox;
import com.bfr.core.gesture.GestureBox;
import com.bfr.desktop.PersonDetector;
import org.opencv.core.Mat;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Lance le détecteur de personnes ET le détecteur de gestes en parallèle sur la même image.
 * Le temps par image devient celui du plus lent des deux, au lieu de leur somme.
 *
 * Les deux détecteurs lisent la même Mat sans la modifier : c'est ce qui rend cela sûr.
 */
public class ParallelVision implements AutoCloseable {

    /** Résultat groupé d'une image. */
    public static class Result {
        public final List<PersonBox> persons;
        public final List<GestureBox> gestures;

        public Result(List<PersonBox> persons, List<GestureBox> gestures) {
            this.persons = persons;
            this.gestures = gestures;
        }
    }

    private final PersonDetector personDetector;
    private final GestureDetector gestureDetector;

    // Deux threads : un par détecteur. "daemon" = ils n'empêchent pas le programme de se fermer.
    private final ExecutorService pool = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "vision-worker");
        t.setDaemon(true);
        return t;
    });

    public ParallelVision(PersonDetector personDetector, GestureDetector gestureDetector) {
        this.personDetector = personDetector;
        this.gestureDetector = gestureDetector;
    }

    /** Lance les deux détections simultanément, puis attend que les deux soient terminées. */
    public Result detect(Mat frame) {
        Future<List<PersonBox>> persons = pool.submit(() -> personDetector.detect(frame));
        Future<List<GestureBox>> gestures = pool.submit(() -> gestureDetector.detect(frame));
        try {
            return new Result(persons.get(), gestures.get());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Détection interrompue", e);
        } catch (ExecutionException e) {
            throw new RuntimeException("Erreur dans un détecteur", e.getCause());
        }
    }

    @Override
    public void close() {
        pool.shutdownNow();
    }
}