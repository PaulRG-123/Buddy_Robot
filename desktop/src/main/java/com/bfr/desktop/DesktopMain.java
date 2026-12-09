package com.bfr.desktop;

import com.bfr.core.Greeter;
import com.bfr.core.Robot;

// Point d'entrée pour tester sur PC, sans robot ni émulateur
public class DesktopMain {
    public static void main(String[] args) {
        Robot robot = new ConsoleRobot();   // robot simulé
        Greeter greeter = new Greeter(robot); // même logique que sur le vrai robot
        greeter.greet("l'alcool");              // affiche le resultat des methodes
    }
}