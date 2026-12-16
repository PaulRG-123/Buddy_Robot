package com.bfr.helloworld.danse;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

import com.bfr.core.danse.LecteurMusique;
import com.bfr.core.danse.Morceau;

import java.util.regex.Pattern;

/**
 * Joue une vidéo avec le lecteur YouTube OFFICIEL (API IFrame) dans une WebView.
 * Conditions YouTube : le lecteur reste visible à l'écran (au moins 200 x 200 px),
 * on n'extrait jamais le son de la vidéo. Il faut Internet, et la vidéo doit autoriser l'intégration
 * (sinon erreur 101 ou 150, et le chef de danse passe sur un morceau local).
 * <p>
 * À vérifier sur le robot : certaines WebView reçoivent l'erreur 152 ou 153 (lecteur mal identifié) ;
 * dans ce cas aussi, le secours local prend le relais.
 */
public class LecteurYoutube implements LecteurMusique {

    private static final Pattern IDENTIFIANT = Pattern.compile("[A-Za-z0-9_-]{11}");

    private final WebView vue;
    private final Handler principal = new Handler(Looper.getMainLooper());
    private volatile Ecouteur ecouteur;
    private volatile boolean lectureAnnoncee;

    public LecteurYoutube(WebView vue) {
        this.vue = vue;
        WebSettings reglages = vue.getSettings();
        reglages.setJavaScriptEnabled(true);
        reglages.setDomStorageEnabled(true);
        reglages.setMediaPlaybackRequiresUserGesture(false);
        vue.addJavascriptInterface(new Pont(), "Tars");
    }

    @Override
    public void jouer(Morceau morceau, Ecouteur e) {
        String id = morceau.reference();
        if (id == null || !IDENTIFIANT.matcher(id).matches()) {
            e.erreur("identifiant de vidéo invalide");
            return;
        }
        principal.post(() -> {
            ecouteur = e;
            lectureAnnoncee = false;
            vue.setVisibility(View.VISIBLE);
            vue.loadDataWithBaseURL("https://www.youtube.com", page(id), "text/html", "utf-8", null);
        });
    }

    @Override
    public void arreter() {
        principal.post(() -> {
            ecouteur = null;
            vue.loadUrl("about:blank");
            vue.setVisibility(View.GONE);
        });
    }

    /** Rappels JavaScript -> Java (thread du pont JavaScript). */
    private class Pont {
        @JavascriptInterface
        public void etat(int etatLecteur) {
            Ecouteur e = ecouteur;
            if (e == null) {
                return;
            }
            if (etatLecteur == 1 && !lectureAnnoncee) {       // 1 = PLAYING
                lectureAnnoncee = true;
                e.enLecture();
            } else if (etatLecteur == 0) {                    // 0 = ENDED
                e.termine();
            }
        }

        @JavascriptInterface
        public void erreur(String code) {
            Ecouteur e = ecouteur;
            if (e != null) {
                e.erreur("YouTube : " + code);
            }
        }
    }

    /** Page minimale : l'identifiant est vérifié par l'expression régulière avant d'être inséré. */
    private static String page(String id) {
        return "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width'>"
                + "<style>html,body{margin:0;height:100%;background:#000}#lecteur{width:100%;height:100%}</style></head><body>"
                + "<div id='lecteur'></div>"
                + "<script>"
                + "function onYouTubeIframeAPIReady(){"
                + " new YT.Player('lecteur',{videoId:'" + id + "',"
                + "  playerVars:{autoplay:1,playsinline:1,controls:0,rel:0},"
                + "  events:{"
                + "   onReady:function(e){e.target.playVideo();},"
                + "   onStateChange:function(e){Tars.etat(e.data);},"
                + "   onError:function(e){Tars.erreur('erreur '+e.data);}"
                + "  }});"
                + "}"
                + "</script>"
                + "<script src='https://www.youtube.com/iframe_api' onerror=\"Tars.erreur('chargement impossible (Internet ?)')\"></script>"
                + "</body></html>";
    }
}
