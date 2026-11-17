package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.SeConnecterParFederation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connexion par le fournisseur d'identité de l'établissement.
 *
 * <p><strong>Réserve.</strong> Ce chemin n'a jamais été éprouvé contre un fournisseur réel : sans
 * Entra ID ni Service d'authentification gouvernemental, ni la découverte, ni la validation de
 * signature, ni la propagation de déconnexion ne peuvent l'être. Il est écrit, couvert par des
 * essais de forme, et <strong>désactivé par défaut</strong> — l'écran de connexion n'affiche rien
 * tant qu'un établissement ne l'a pas configuré. Il ne doit pas être présenté comme vérifié.
 *
 * <p>Trois adresses seulement, toutes en lecture : l'offre, le départ, le retour. Le retour est
 * une redirection du navigateur — c'est le fournisseur qui l'y envoie —, et non un appel de
 * l'interface ; il rend donc une redirection, jamais du JSON.
 */
@RestController
@RequestMapping("/api/session/federation")
public class FederationController {

    /** Attribut de session portant l'état, le temps de l'aller-retour. */
    private static final String ETAT_EN_COURS = "telesoin.federation.etat";

    private final SeConnecterParFederation seConnecter;
    private final EtablirLaSessionHttp etablir;
    private final String retourApplication;

    public FederationController(SeConnecterParFederation seConnecter, EtablirLaSessionHttp etablir,
                                @Value("${telesoin.federation.retour-application:/}")
                                String retourApplication) {
        this.seConnecter = seConnecter;
        this.etablir = etablir;
        this.retourApplication = retourApplication;
    }

    public record VueOffre(boolean disponible, String libelle) {
    }

    /**
     * Y a-t-il une fédération, et sous quel nom ?
     *
     * <p>Ouverte sans authentification : c'est l'écran de connexion qui l'interroge, et il n'a par
     * définition aucune session. Elle ne dit rien d'un compte — seulement à qui l'établissement a
     * confié l'authentification, ce qui figure de toute façon sur le bouton.
     */
    @GetMapping
    public VueOffre offre() {
        SeConnecterParFederation.Offre offre = seConnecter.offre();
        return new VueOffre(offre.disponible(), offre.libelle());
    }

    public record VueDepart(String adresse) {
    }

    /**
     * Où envoyer la personne.
     *
     * <p>L'état est retenu dans la session côté serveur et n'est pas rendu : c'est ce qui permet,
     * au retour, de comparer à autre chose qu'à la requête elle-même.
     */
    @GetMapping("/depart")
    public VueDepart partir(HttpServletRequest requete) {
        SeConnecterParFederation.Depart depart = seConnecter.commencer();
        requete.getSession(true).setAttribute(ETAT_EN_COURS, depart.etat());
        return new VueDepart(depart.adresse());
    }

    /**
     * Retour du fournisseur — une redirection, pas un appel de l'interface.
     *
     * <p>L'état est <strong>consommé</strong>, qu'il concorde ou non : un état qui resterait
     * valable autoriserait à rejouer le même retour.
     *
     * <p>Le refus n'est pas détaillé dans l'adresse de retour : ce que l'on écrirait là figurerait
     * dans l'historique du navigateur et dans les journaux de tout intermédiaire.
     */
    @GetMapping("/retour")
    public ResponseEntity<Void> revenir(HttpServletRequest requete, HttpServletResponse reponse,
                                        @RequestParam(required = false) String code,
                                        @RequestParam(required = false) String state) {
        HttpSession session = requete.getSession(false);
        Object attendu = session == null ? null : session.getAttribute(ETAT_EN_COURS);
        if (session != null) {
            session.removeAttribute(ETAT_EN_COURS);
        }

        OuvrirUneSession.PremiereEtape etape;
        try {
            etape = seConnecter.achever(code, state, attendu == null ? null : attendu.toString());
        } catch (AccesRefuse refus) {
            return versLApplication("refus");
        }

        etablir.renouveler(requete);

        if (etape.secondFacteurExige()) {
            // Le fournisseur a peut-être exigé un second facteur de son côté ; nous n'en avons
            // aucune preuve vérifiable. Le facteur local reste donc exigé, faute de quoi la
            // fédération deviendrait le moyen de le contourner.
            requete.getSession(true).setAttribute(EtablirLaSessionHttp.COMPTE_EN_ATTENTE, etape.identifiantCompte());
            return versLApplication("second-facteur");
        }

        etablir.deposer(requete, reponse, etape.session());
        return versLApplication("ok");
    }

    private ResponseEntity<Void> versLApplication(String issue) {
        String separateur = retourApplication.contains("?") ? "&" : "?";
        URI destination = URI.create(retourApplication + separateur + "federation="
                + URLEncoder.encode(issue, StandardCharsets.UTF_8));
        return ResponseEntity.status(HttpStatus.FOUND).location(destination).build();
    }
}
