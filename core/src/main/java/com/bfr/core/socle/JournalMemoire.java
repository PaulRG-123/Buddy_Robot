package com.bfr.core.socle;

import java.util.ArrayList;
import java.util.List;

/**
 * Journal gardé en mémoire : la régie peut l'afficher ou l'exporter comme preuve,
 * et les tests peuvent vérifier ce qui a été écrit. Peut relayer vers un autre journal.
 */
public final class JournalMemoire implements Journal {

    private final List<EntreeJournal> entrees = new ArrayList<>();
    private final Journal relais;

    public JournalMemoire() {
        this(null);
    }

    public JournalMemoire(Journal relais) {
        this.relais = relais;
    }

    @Override
    public synchronized void ecrire(EntreeJournal entree) {
        entrees.add(entree);
        if (relais != null) {
            relais.ecrire(entree);
        }
    }

    public synchronized List<EntreeJournal> entrees() {
        return new ArrayList<>(entrees);
    }

    /** Vrai si une entrée de ce type contient ce fragment de texte. */
    public synchronized boolean contient(String type, String fragment) {
        for (EntreeJournal e : entrees) {
            if (e.type().equals(type) && e.message().contains(fragment)) {
                return true;
            }
        }
        return false;
    }
}
