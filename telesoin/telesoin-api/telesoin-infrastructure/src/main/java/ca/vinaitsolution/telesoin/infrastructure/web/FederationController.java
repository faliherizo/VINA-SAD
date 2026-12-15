package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.SeConnecterParFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connexion par le fournisseur d'identités de l'établissement (devis 18.1, 18.9, 18.12; ADR-0025).
 *
 * <p>Trois adresses, toutes en lecture : les offres, le départ, le retour. Le retour est une
 * redirection du navigateur — c'est le fournisseur qui l'y envoie —, et non un appel de
 * l'interface ; il rend donc une redirection, jamais du JSON. Le témoin de session
 * ({@code SameSite=Lax}) accompagne cette navigation de premier niveau : la demande retenue au
 * départ est bien retrouvée au retour.
 */
@RestController
@RequestMapping("/api/session/federation")
public class FederationController {

    /** Attribut de session portant la demande en cours, le temps de l'aller-retour. */
    private static final String DEMANDE_EN_COURS = "telesoin.federation.demande";

    private final SeConnecterParFederation seConnecter;
    private final EtablirLaSessionHttp etablir;
    private final FreinDesTentatives frein;
    private final String retourApplication;

    public FederationController(SeConnecterParFederation seConnecter, EtablirLaSessionHttp etablir,
                                FreinDesTentatives frein,
                                @Value("${telesoin.federation.retour-application:/connexion}")
                                String retourApplication) {
        this.seConnecter = seConnecter;
        this.etablir = etablir;
        this.frein = frein;
        this.retourApplication = retourApplication;
    }

    public record VueOffre(String etablissement, String libelle) {
    }

    /**
     * Les fournisseurs offerts, un par établissement qui l'a activé.
     *
     * <p>Ouverte sans authentification : c'est l'écran de connexion qui l'interroge. Elle ne dit
     * rien d'un compte — seulement quels établissements ont confié l'authentification à quel
     * fournisseur, ce qui figure de toute façon sur leurs boutons.
     */
    @GetMapping
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public List<VueOffre> offres() {
        return seConnecter.offres().stream().map(offre -> new VueOffre(offre.etablissement(), offre.libelle()))
                .toList();
    }

    public record VueDepart(String adresse) {
    }

    /**
     * Où envoyer la personne.
     *
     * <p>La demande — état, nonce, vérificateur PKCE — est retenue dans la session côté serveur et
     * n'est pas rendue : c'est ce qui permet, au retour, de comparer à autre chose qu'à la requête
     * elle-même, et c'est ce qui garde le vérificateur hors du navigateur.
     *
     * @param invite {@code reauthentification} pour confirmer l'identité de la session en cours
     */
    @GetMapping("/depart")
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public VueDepart partir(HttpServletRequest requete, @RequestParam String etablissement,
                            @RequestParam(required = false) String invite) {
        frein.exiger(requete.getRemoteAddr(), null);
        boolean reauthentification = "reauthentification".equals(invite);
        String compteAttendu = null;
        if (reauthentification) {
            HttpSession session = requete.getSession(false);
            compteAttendu = EtablirLaSessionHttp.identiteOuverteParConnexion(session)
                    .flatMap(identite -> EtablirLaSessionHttp.compteDeConnexion(session))
                    .orElseThrow(() -> new AccesRefuse("refus.infrastructure.web.aucune-session-reauthentifier",
                            "Aucune session à réauthentifier."));
        }
        SeConnecterParFederation.Depart depart = seConnecter.commencer(etablissement,
                reauthentification ? Invite.REAUTHENTIFICATION : Invite.CONNEXION, compteAttendu);
        requete.getSession(true).setAttribute(DEMANDE_EN_COURS, DemandeRetenue.de(depart.demande()));
        return new VueDepart(depart.adresse());
    }

    /**
     * Retour du fournisseur — une redirection, pas un appel de l'interface.
     *
     * <p>La demande est <strong>consommée</strong>, qu'elle concorde ou non : une demande qui
     * resterait valable autoriserait à rejouer le même retour. Le refus n'est pas détaillé dans
     * l'adresse : ce qu'on y écrirait figurerait dans l'historique du navigateur.
     */
    @GetMapping("/retour")
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public ResponseEntity<Void> revenir(HttpServletRequest requete, HttpServletResponse reponse,
                                        @RequestParam(required = false) String code,
                                        @RequestParam(required = false) String state) {
        frein.exiger(requete.getRemoteAddr(), null);
        HttpSession session = requete.getSession(false);
        DemandeDeFederation demande = session != null
                && session.getAttribute(DEMANDE_EN_COURS) instanceof DemandeRetenue retenue ? retenue.versDomaine() : null;
        if (session != null) {
            session.removeAttribute(DEMANDE_EN_COURS);
        }
        if (demande != null && demande.invite() == Invite.REAUTHENTIFICATION) {
            return reauthentifier(session, code, state, demande);
        }
        SeConnecterParFederation.Achevement fin;
        try {
            fin = seConnecter.achever(code, state, demande);
        } catch (AccesRefuse refus) {
            return versLApplication("refus");
        }
        etablir.renouveler(requete);
        OuvrirUneSession.PremiereEtape etape = fin.etape();
        if (etape.secondFacteurExige()) {
            HttpSession attente = requete.getSession(true);
            attente.setAttribute(EtablirLaSessionHttp.COMPTE_EN_ATTENTE, etape.identifiantCompte());
            attente.setAttribute(EtablirLaSessionHttp.FEDERATION_EN_ATTENTE,
                    new EtablirLaSessionHttp.FederationEnAttente(fin.etablissement(), fin.valableJusqua()));
            return versLApplication("second-facteur");
        }
        try {
            etablir.deposer(requete, reponse, etape.session());
        } catch (AccesVhpRefuse ferme) {
            return versLApplication(ferme.issue());
        }
        return versLApplication("ok");
    }

    private ResponseEntity<Void> reauthentifier(HttpSession session, String code, String state,
                                                DemandeDeFederation demande) {
        try {
            Instant instant = seConnecter.reauthentifier(code, state, demande);
            EtablirLaSessionHttp.constaterUneReauthentification(session, instant);
            return versLApplication("reauthentifiee");
        } catch (AccesRefuse refus) {
            return versLApplication("reauthentification-refusee");
        }
    }

    private ResponseEntity<Void> versLApplication(String issue) {
        String separateur = retourApplication.contains("?") ? "&" : "?";
        URI destination = URI.create(retourApplication + separateur + "federation="
                + URLEncoder.encode(issue, StandardCharsets.UTF_8));
        return ResponseEntity.status(HttpStatus.FOUND).location(destination).build();
    }

    /** La demande, sous une forme que le conteneur peut sérialiser avec la session. */
    private record DemandeRetenue(String etablissement, String etat, String nonce, String verificateur,
                                  Invite invite, Instant creeeA, String compteAttendu) implements Serializable {

        static DemandeRetenue de(DemandeDeFederation demande) {
            return new DemandeRetenue(demande.etablissement().code(), demande.etat(), demande.nonce(),
                    demande.verificateur(), demande.invite(), demande.creeeA(), demande.compteAttendu());
        }

        DemandeDeFederation versDomaine() {
            return new DemandeDeFederation(new IdentifiantEtablissement(etablissement), etat, nonce, verificateur,
                    invite, creeeA, compteAttendu);
        }
    }
}
