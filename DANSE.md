# TARS Danse : Buddy danse en musique sur commande vocale

Icône séparée « TARS Danse » dans le menu du robot (activité `danse.DanseActivity`) : le `MainActivity` de l'équipe n'est pas touché.

## Utilisation

- Dire « **TARS, danse !** » ou « **Buddy, mets de la musique** » (le nom du robot est obligatoire pour lancer).
- Dire « **stop** », « **arrête** », « **ça suffit** » (sans le nom), ou toucher le bouton **STOP**.
- Bouton « Danser » pour tester sans la voix.

Buddy hoche et tourne la tête en rythme, change la couleur de ses LEDs à chaque mesure et anime son visage. **Jamais les roues** : la danse est une mission stationnaire du socle, autorisée sans armement opérateur, et un arrêt local la coupe aussitôt.

## Musique

- **YouTube** : lecteur officiel intégré, **visible à l'écran** pendant la lecture (règle YouTube : on n'extrait jamais le son). Il faut Internet et une vidéo qui autorise l'intégration.
- **Secours automatique** : si YouTube échoue ou ne démarre pas en 15 s, un des 8 morceaux de danse de BuddyOS (`os_dance_xx.mp3`) prend le relais.
- Ajouter des vidéos : tableau `VIDEOS_YOUTUBE` dans `DanseActivity` (identifiant à 11 caractères, tempo en bpm, mots-clés pour les demander à la voix : « TARS, danse sur … »).
- Démonstration publique : préférer une musique libre de droits.

## Code

| Où | Quoi |
|---|---|
| `core/.../danse/InterpreteurVocal` | Phrase reconnue → danser / arrêter (arrêt prioritaire, nom exigé pour danser). |
| `core/.../danse/Choregraphie` | Gestes calés sur le tempo, dans les limites des moteurs de la tête. |
| `core/.../danse/ChefDeDanse` | Orchestration : socle, musique, secours, durée max 2 min, rappels en retard ignorés. |
| `app/.../danse/BuddyDanseur` | Tête, LEDs, visage via le SDK. |
| `app/.../danse/LecteurYoutube`, `LecteurLocal` | Lecteur YouTube officiel (WebView) et MP3 du robot. |
| `app/.../danse/EcouteVocale` | Reconnaissance vocale hors ligne Cerence, en français. Les phrases ne sont jamais journalisées. |

Tests : `gradlew :core:test` (25 tests pour la danse).

## À vérifier sur le robot (non testé)

1. Dossier des musiques : `adb shell ls /sdcard/Music` (attendu : `os_dance_01.mp3`...), accepter la permission de stockage au premier lancement.
2. Sens de la tête : si elle part du mauvais côté, inverser `SIGNE_OUI` / `SIGNE_NON` dans `BuddyDanseur`.
3. YouTube dans la WebView : en cas d'erreur 152 ou 153, le secours local joue à la place.
4. Tempo réel des morceaux (120 bpm par défaut) pour que les gestes tombent sur le rythme.
5. Reconnaissance vocale pendant la musique : la musique peut gêner la compréhension ; le bouton STOP reste toujours disponible.
6. BuddyOS 1.5 : si « OK Buddy » met l'appli en pause pendant la danse, voir le skill deploying-apps-to-buddy (priorité `WAKE_UP`).
