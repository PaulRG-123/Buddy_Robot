package com.bfr.core;

// Logique métier pure : aucune dépendance Android ni Buddy.
// On peut donc l'exécuter et la tester sur un PC.
public class Greeter {

    // Le robot est "injecté" : on ne sait pas s'il est réel ou simulé
    private final Robot robot;

    public Greeter(Robot robot) {
        this.robot = robot;
    }

    // Exemple de fonctionnalité : saluer quelqu'un par son prénom
    public void greet(String name) {
        // On adapte le message selon que le prénom est fourni ou non
        // Avant : if (name == null || name.isBlank()) / Le projet necessite une methode plus ancienne
        if (name == null || name.trim().isEmpty()) {
            robot.say("C'est bon !");
        } else {
            robot.say("C'est bon " + name + " !");
        }
    }
}