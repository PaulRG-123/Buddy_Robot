package com.bfr.core.socle;

import java.util.ArrayList;
import java.util.List;

/**
 * Robot simulé pour le PC et les tests : enregistre chaque appel et peut simuler une panne
 * sur une méthode donnée, pour vérifier que le socle réagit correctement (T10, T13).
 */
public final class RobotSimule implements ActionneursRobot {

    private final List<String> appels = new ArrayList<>();
    private final boolean afficher;
    private String methodeEnPanne;

    public RobotSimule() {
        this(false);
    }

    /** @param afficher true pour afficher chaque appel dans la console */
    public RobotSimule(boolean afficher) {
        this.afficher = afficher;
    }

    /** La prochaine utilisation de cette méthode (ex. "say", "arreterMoteurs") lèvera une exception. */
    public synchronized void tomberEnPanneSur(String methode) {
        this.methodeEnPanne = methode;
    }

    public synchronized void reparer() {
        this.methodeEnPanne = null;
    }

    public synchronized List<String> appels() {
        return new ArrayList<>(appels);
    }

    /** Nombre d'appels à cette méthode. */
    public synchronized int nombreAppels(String methode) {
        int n = 0;
        for (String a : appels) {
            if (a.equals(methode) || a.startsWith(methode + "(")) {
                n++;
            }
        }
        return n;
    }

    @Override
    public void say(String text) {
        enregistrer("say", text);
    }

    @Override
    public void exprimer(Expression expression) {
        enregistrer("exprimer", expression.name());
    }

    @Override
    public void regarder(Cible cible) {
        enregistrer("regarder", cible.name());
    }

    @Override
    public void couperParole() {
        enregistrer("couperParole", null);
    }

    @Override
    public void arreterMoteurs() {
        enregistrer("arreterMoteurs", null);
    }

    @Override
    public void turnBody(float degrees) {
        enregistrer("turnBody", String.valueOf(degrees));
    }

    private synchronized void enregistrer(String methode, String argument) {
        if (methode.equals(methodeEnPanne)) {
            throw new IllegalStateException("panne simulée sur " + methode);
        }
        String ligne = argument == null ? methode : methode + "(" + argument + ")";
        appels.add(ligne);
        if (afficher) {
            System.out.println("            [robot simulé] " + ligne);
        }
    }
}
