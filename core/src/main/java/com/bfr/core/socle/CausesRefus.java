package com.bfr.core.socle;

/** Causes de refus renvoyées à la passerelle et affichées en régie. Valeurs stables : ne pas les renommer. */
public final class CausesRefus {

    public static final String COMMANDE_MALFORMEE = "commande_malformee";
    public static final String SESSION_INVALIDE = "session_invalide";
    public static final String ACTION_INCONNUE = "action_inconnue";
    public static final String TTL_INVALIDE = "ttl_invalide";
    public static final String HORODATAGE_INVALIDE = "horodatage_invalide";
    public static final String EXPIREE = "expiree";
    public static final String ANTERIEURE_ARRET = "anterieure_arret";
    public static final String ETAT_INCOMPATIBLE = "etat_incompatible";
    public static final String PARAMETRE_INVALIDE = "parametre_invalide";
    public static final String CANAL_VOCAL_OCCUPE = "canal_vocal_occupe";
    public static final String MISSION_INCONNUE = "mission_inconnue";
    public static final String AUTORISATION_REQUISE = "autorisation_requise";

    private CausesRefus() {
    }
}
