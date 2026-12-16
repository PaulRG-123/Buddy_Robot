package com.bfr.core.socle;

/**
 * Catalogue fermé des actions autorisées (cahier des charges §4, outils MCP proposés).
 * Le modèle ne dispose ni de commandes moteur brutes ni d'autre outil (ARC-02).
 */
public enum Action {
    SET_EXPRESSION("set_expression"),
    LOOK_AT_TARGET("look_at_target"),
    SPEAK("speak"),
    START_MISSION("start_mission"),
    GET_ROBOT_STATE("get_robot_state"),
    STOP_MISSION("stop_mission");

    private final String nomOutil;

    Action(String nomOutil) {
        this.nomOutil = nomOutil;
    }

    /** Nom de l'outil tel qu'il circule sur la passerelle. */
    public String nomOutil() {
        return nomOutil;
    }

    /** Action correspondant au nom d'outil, ou null si elle n'est pas au catalogue. */
    public static Action depuis(String nomOutil) {
        for (Action a : values()) {
            if (a.nomOutil.equals(nomOutil)) {
                return a;
            }
        }
        return null;
    }
}
