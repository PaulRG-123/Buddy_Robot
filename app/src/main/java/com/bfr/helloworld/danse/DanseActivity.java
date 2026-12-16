package com.bfr.helloworld.danse;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.WebView;
import android.widget.TextView;

import com.bfr.buddysdk.BuddyActivity;
import com.bfr.buddysdk.BuddySDK;
import com.bfr.core.danse.CatalogueMusique;
import com.bfr.core.danse.ChefDeDanse;
import com.bfr.core.danse.Morceau;
import com.bfr.core.socle.Horloge;
import com.bfr.core.socle.Journal;
import com.bfr.core.socle.Superviseur;
import com.bfr.helloworld.R;

/**
 * Écran « TARS Danse » : Buddy danse en musique sur commande vocale (« TARS, danse ! »),
 * sans jamais utiliser ses roues. Arrêt : dire « stop » / « arrête », ou le bouton STOP.
 * Activité séparée de MainActivity pour ne pas toucher au travail du reste de l'équipe.
 */
public class DanseActivity extends BuddyActivity {

    private static final String TAG = "TarsDanse";
    private static final long PERIODE_TICK_MS = 50;
    private static final int DEMANDE_STOCKAGE = 7;

    /**
     * Vidéos YouTube jouables. Identifiant = les 11 caractères après « v= » dans l'adresse de la vidéo.
     * Mesurer le tempo (bpm) de chaque morceau ; vérifier que la vidéo autorise l'intégration ;
     * pour la démonstration publique, préférer une musique libre de droits.
     * Exemple : new Morceau("Mon titre", Morceau.Source.YOUTUBE, "XXXXXXXXXXX", 120, "mon titre"),
     */
    private static final Morceau[] VIDEOS_YOUTUBE = {
            // https://www.youtube.com/watch?v=7g-WbxzopTY : tempo d'environ 160 bpm (SongBPM, à confirmer à l'oreille).
            // Buddy danse en demi-tempo (80) : un geste tous les deux temps, plus doux pour les moteurs de la tête.
            // Premier de la liste : c'est aussi le morceau joué quand on dit simplement « TARS, danse ».
            new Morceau("Bumble Bee (Yoshiko x Tatsunoshin)", Morceau.Source.YOUTUBE, "7g-WbxzopTY", 80,
                    "bumble bee", "bumblebee", "abeille"),
    };

    private final Handler principal = new Handler(Looper.getMainLooper());
    private final Horloge horloge = Horloge.systeme();
    private final Journal journal = entree -> Log.i(TAG, entree.toString());

    private Superviseur superviseur;
    private ChefDeDanse chef;
    private EcouteVocale ecoute;
    private TextView etat;
    private boolean sdkPret;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            chef.tick();
            afficherEtat();
            principal.postDelayed(this, PERIODE_TICK_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_danse);
        etat = findViewById(R.id.etatDanse);
        WebView video = findViewById(R.id.videoYoutube);

        CatalogueMusique catalogue = CatalogueMusique.avecMusiquesBuddyOS();
        for (Morceau m : VIDEOS_YOUTUBE) {
            catalogue.ajouter(m);
        }
        superviseur = new Superviseur(horloge, journal);
        chef = new ChefDeDanse(superviseur, new BuddyDanseur(), new LecteurYoutube(video), new LecteurLocal(),
                catalogue, horloge, journal);
        ecoute = new EcouteVocale(phrase -> chef.entendu(phrase));

        findViewById(R.id.boutonDanser).setOnClickListener(v -> chef.demarrer(null));
        findViewById(R.id.boutonStop).setOnClickListener(v -> chef.arreter("bouton STOP"));

        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, DEMANDE_STOCKAGE);
        }
    }

    /** Services Buddy prêts : premier endroit où le SDK est utilisable. */
    @Override
    public void onSDKReady() {
        BuddySDK.UI.setViewAsFace(findViewById(R.id.view_face));
        superviseur.servicesPrets();
        sdkPret = true;
        ecoute.demarrer();
    }

    @Override
    protected void onResume() {
        super.onResume();
        principal.post(tick);
        if (sdkPret) {
            ecoute.demarrer();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        principal.removeCallbacks(tick);
        chef.pauseApplication();
        ecoute.arreter();
    }

    private void afficherEtat() {
        ChefDeDanse.Etat e = chef.etat();
        Morceau m = chef.morceau();
        if (e == ChefDeDanse.Etat.REPOS) {
            etat.setText(sdkPret ? "Dis « TARS, danse ! »" : "Démarrage des services Buddy…");
        } else {
            etat.setText((e == ChefDeDanse.Etat.DEMARRAGE ? "Lancement : " : "♪ ") + (m == null ? "" : m.titre()));
        }
    }
}
