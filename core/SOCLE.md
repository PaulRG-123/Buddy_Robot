# Socle TARS (module `core`, paquet `com.bfr.core.socle`)

Java pur, sans dépendance Android ni Buddy : il se teste sur PC. L'app Android et la passerelle Hermes s'y branchent.

## Ce qu'il fait

| Classe | Rôle | Exigences |
|---|---|---|
| `Superviseur` | Machine à états : supervision, dialogue, mission, mobilité. Seule classe qui modifie l'état. | §17, §23, T08 |
| `ControleurCommandes` | Point d'entrée unique des commandes : validation du contrat puis exécution sur le robot. | §4, §17, T10, T13 |
| `ChienDeGarde` | Battement régie toutes les 200 ms ; plus de 1 s sans battement → arrêt local et désarmement. | MOB 07, PER 03 |
| `ActionneursRobot` | Ce que le socle demande au robot. Étend `Robot` (inchangée). | |
| `RobotSimule` | Robot de test : enregistre les appels, peut simuler une panne. | |
| `Commande`, `ResultatCommande`, `CausesRefus` | Contrat de commandes et causes de refus stables. | §17 |
| `Expression`, `Cible`, `CatalogueMissions`, `Action` | Catalogues fermés : rien d'autre n'est exécutable. | AGT 01, ARC-02 |
| `Journal`, `JournalMemoire` | Journal horodaté (session, commande, transition, cause). | OPS-02 |

Règles appliquées par `ControleurCommandes.soumettre`, dans l'ordre :
1. `stop_mission` est toujours exécuté, même venant d'une autre session.
2. Un `commandId` déjà traité renvoie le même résultat, sans réexécution.
3. Une commande d'une autre session est refusée (`session_invalide`).
4. Validité : ttl entre 1 ms et 30 s, pas de date dans le futur, pas expirée, pas émise avant le dernier arrêt.
5. Robot `PRET` exigé, sauf `get_robot_state`.
6. Paramètres issus des catalogues ; mission mobile : ttl ≤ 1 s et autorisation = référence d'armement de la régie.

## Lancer

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot'
.\gradlew.bat :core:test        # tests JUnit
chcp 65001                      # accents corrects dans la console
.\gradlew.bat :core:demoSocle   # scénario complet sans robot
```

## Brancher l'app Android (à faire)

1. `BuddyRobot implements ActionneursRobot` : `say` → `BuddySDK.Speech.startSpeaking(texte, ITTSCallback)` et, dans le callback, `controleur.notifierFinParole(...)` ; `exprimer` → `BuddySDK.UI.setMood(...)` ; `regarder` → `BuddySDK.UI.lookAt(...)` ; `couperParole` → `BuddySDK.Speech.stopSpeaking()` ; `arreterMoteurs` → `BuddySDK.USB.emergencyStopMotors(cb)`.
2. Dans `MainActivity` : `onSDKReady()` → `superviseur.servicesPrets()` ; `onPause()` → `controleur.pauseApplication()` ; un bouton d'arrêt local → `controleur.arretLocal("bouton")` ; un minuteur de 100 ms → `chienDeGarde.verifier()`.
3. Journal relayé vers Logcat.

## Limites connues

- Les missions ne sont pas exécutées ici : le socle les autorise et suit leur état ; le directeur de mission (LT-05) appellera `notifierFinMission`.
- Pas encore de liaison réseau authentifiée avec la passerelle (le contrat est prêt pour la recevoir).
- La correspondance des six expressions avec les expressions Buddy est une proposition, à valider sur le robot (UX-01).
