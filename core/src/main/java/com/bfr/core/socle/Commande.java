package com.bfr.core.socle;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Commande reçue de la passerelle (cahier des charges §17, « Champs obligatoires des commandes ») :
 * identifiant unique, session, action, paramètres, date d'émission, durée de validité et,
 * pour une action mobile, la référence d'armement opérateur (qui ne vient jamais du modèle).
 * <p>
 * emiseMs est exprimée dans l'horloge du robot : la passerelle doit être synchronisée
 * (écart maximal de 100 ms pour armer la mobilité, §17 « Délais et synchronisation »).
 */
public final class Commande {

    private final String commandeId;
    private final String sessionId;
    private final String action;
    private final Map<String, String> parametres;
    private final long emiseMs;
    private final long ttlMs;
    private final String autorisation;

    private Commande(Builder b) {
        this.commandeId = b.commandeId;
        this.sessionId = b.sessionId;
        this.action = b.action;
        this.parametres = Collections.unmodifiableMap(new HashMap<>(b.parametres));
        this.emiseMs = b.emiseMs;
        this.ttlMs = b.ttlMs;
        this.autorisation = b.autorisation;
    }

    public String commandeId() { return commandeId; }
    public String sessionId() { return sessionId; }
    public String action() { return action; }
    public Map<String, String> parametres() { return parametres; }
    public String parametre(String nom) { return parametres.get(nom); }
    public long emiseMs() { return emiseMs; }
    public long ttlMs() { return ttlMs; }
    public String autorisation() { return autorisation; }

    public static Builder nouvelle(String commandeId, String sessionId, String action) {
        return new Builder(commandeId, sessionId, action);
    }

    @Override
    public String toString() {
        return action + "#" + commandeId + " session=" + sessionId + " params=" + parametres
                + " emise=" + emiseMs + " ttl=" + ttlMs + (autorisation == null ? "" : " autorisation=***");
    }

    /** Construction pas à pas. ttl vaut 0 par défaut : une commande sans validité explicite est refusée. */
    public static final class Builder {
        private final String commandeId;
        private final String sessionId;
        private final String action;
        private final Map<String, String> parametres = new HashMap<>();
        private long emiseMs;
        private long ttlMs;
        private String autorisation;

        private Builder(String commandeId, String sessionId, String action) {
            this.commandeId = commandeId;
            this.sessionId = sessionId;
            this.action = action;
        }

        public Builder param(String nom, String valeur) {
            parametres.put(nom, valeur);
            return this;
        }

        public Builder emiseA(long emiseMs) {
            this.emiseMs = emiseMs;
            return this;
        }

        public Builder ttl(long ttlMs) {
            this.ttlMs = ttlMs;
            return this;
        }

        public Builder autorisation(String autorisation) {
            this.autorisation = autorisation;
            return this;
        }

        public Commande build() {
            return new Commande(this);
        }
    }
}
