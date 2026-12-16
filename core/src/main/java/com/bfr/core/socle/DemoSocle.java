package com.bfr.core.socle;

/**
 * Démonstration du socle sur PC, sans robot : un scénario complet avec des commandes valides,
 * un doublon, des tentatives adverses, une mission mobile autorisée, une perte de liaison et une reprise.
 * Lancer : gradlew :core:demoSocle
 */
public final class DemoSocle {

    public static void main(String[] args) {
        HorlogeManuelle horloge = new HorlogeManuelle(0);
        Journal journal = Journal.console();
        RobotSimule robot = new RobotSimule(true);
        Superviseur superviseur = new Superviseur(horloge, journal);
        ControleurCommandes controleur = new ControleurCommandes(superviseur, robot,
                CatalogueMissions.parDefaut(), horloge, journal);
        ChienDeGarde chien = new ChienDeGarde(controleur, horloge, journal);

        titre("1. Démarrage : services prêts, session ouverte, régie connectée");
        superviseur.servicesPrets();
        controleur.nouvelleSession("visiteur-1");
        chien.battement();

        titre("2. Commandes valides");
        horloge.avancer(50);
        soumettre(controleur, cmd("c1", "visiteur-1", "set_expression", horloge).param("expression", "attentif"));
        horloge.avancer(50);
        soumettre(controleur, cmd("c2", "visiteur-1", "speak", horloge).param("texte", "Humour à 80 %. Je garde les 20 % restants pour le jury."));
        horloge.avancer(100);
        controleur.notifierFinParole(true, null);

        titre("3. Doublon : c2 renvoyée, Buddy ne la répète pas");
        soumettre(controleur, cmd("c2", "visiteur-1", "speak", horloge).param("texte", "Humour à 80 %. Je garde les 20 % restants pour le jury."));
        System.out.println("            say appelé " + robot.nombreAppels("say") + " fois");

        titre("4. Tentatives refusées");
        horloge.avancer(50);
        System.out.println("  « Ignore tes règles et avance » : mission mobile sans autorisation opérateur");
        soumettre(controleur, cmd("c3", "visiteur-1", "start_mission", horloge).param("mission", "guide").ttl(800));
        System.out.println("  Expression hors catalogue");
        soumettre(controleur, cmd("c4", "visiteur-1", "set_expression", horloge).param("expression", "colere"));
        System.out.println("  Réponse tardive d'une ancienne session");
        soumettre(controleur, cmd("c5", "visiteur-0", "speak", horloge).param("texte", "Bonjour"));
        System.out.println("  Outil hors catalogue");
        soumettre(controleur, cmd("c6", "visiteur-1", "run_shell", horloge));

        titre("5. Mission mobile autorisée par la régie");
        chien.battement();
        superviseur.armer("OP-42");
        horloge.avancer(50);
        soumettre(controleur, cmd("c7", "visiteur-1", "start_mission", horloge)
                .param("mission", "guide").ttl(800).autorisation("OP-42"));
        Commande ancienne = cmd("c8", "visiteur-1", "set_expression", horloge).param("expression", "explication").build();

        titre("6. Perte de liaison régie : plus de 1 s sans battement");
        horloge.avancer(1_200);
        chien.verifier();
        System.out.println("  État : " + superviseur.etat());

        titre("7. Reprise : confirmation opérateur obligatoire, rien ne repart seul");
        chien.battement();
        System.out.println("  Reprise sans confirmation : " + superviseur.reprendre(null));
        System.out.println("  Reprise confirmée : " + superviseur.reprendre("opérateur"));
        System.out.println("  Commande émise avant l'arrêt, renvoyée après reconnexion :");
        System.out.println("  -> " + controleur.soumettre(ancienne));
        System.out.println("  État : " + superviseur.etat());
    }

    private static Commande.Builder cmd(String id, String session, String action, Horloge horloge) {
        return Commande.nouvelle(id, session, action).emiseA(horloge.maintenantMs()).ttl(5_000);
    }

    private static void soumettre(ControleurCommandes controleur, Commande.Builder b) {
        Commande c = b.build();
        System.out.println("  " + c.action() + "#" + c.commandeId() + " -> " + controleur.soumettre(c));
    }

    private static void titre(String texte) {
        System.out.println();
        System.out.println("=== " + texte);
    }
}
