package com.bfr.desktop;

import com.bfr.core.Robot;

// "Faux" robot pour le desktop : il fait l'implémentation de l'interface
public class ConsoleRobot implements Robot {


    @Override
    public void say(String text) {
        System.out.println("[Buddy dit] " + text);
    }
    @Override
    public void turnBody(float degrees) {
        System.out.printf("[Buddy pivote de %.1f°]%n", degrees);
    }
}