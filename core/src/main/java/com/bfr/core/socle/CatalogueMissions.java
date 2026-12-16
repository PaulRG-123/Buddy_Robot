package com.bfr.core.socle;

import java.util.LinkedHashMap;
import java.util.Map;

/** Missions prévalidées : seules celles-ci peuvent être lancées par start_mission (AGT 01). */
public final class CatalogueMissions {

    private final Map<String, Boolean> missions = new LinkedHashMap<>();

    /** Les trois missions du cahier des charges (§2) : Explorer et Défi sont stationnaires, Guide se déplace. */
    public static CatalogueMissions parDefaut() {
        return new CatalogueMissions()
                .ajouter("explorer", false)
                .ajouter("defi", false)
                .ajouter("guide", true);
    }

    public synchronized CatalogueMissions ajouter(String nom, boolean mobile) {
        missions.put(nom, mobile);
        return this;
    }

    public synchronized boolean contient(String nom) {
        return missions.containsKey(nom);
    }

    public synchronized boolean estMobile(String nom) {
        Boolean mobile = missions.get(nom);
        return mobile != null && mobile;
    }
}
