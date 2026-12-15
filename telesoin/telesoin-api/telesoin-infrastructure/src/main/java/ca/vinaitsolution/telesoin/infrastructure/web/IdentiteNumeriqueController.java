package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.SeConnecterParIdentiteNumerique;
import ca.vinaitsolution.telesoin.application.usager.ActiverParIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.identite.GarantieDIdentiteInsuffisante;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueDejaLiee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonLiee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonOfferte;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Identité numérique citoyenne — en cible le SQIN, simulé en démonstration — pour les usagers et leurs proches
 * (US-649, ADR-0264; devis 18.1, 18.2, 18.4, 18.12).
 *
 * <p>Deux départs, un seul retour : le départ de l'activation ({@code POST /api/activation/identite-numerique}), qui
 * exige la preuve de l'invitation, et celui de la connexion ({@code GET /api/session/identite-numerique/depart}). Le
 * fournisseur ne connaît qu'une adresse de retour, déclarée exactement chez lui; l'aller-retour retenu en session dit
 * lequel des deux s'achève, et il est <strong>consommé</strong> au retour, qu'il concorde ou non.
 *
 * <p>Le retour est une redirection du navigateur, jamais du JSON; l'issue y est un mot, jamais le motif d'un refus, que
 * l'historique du navigateur conserverait.
 */
@RestController
public class IdentiteNumeriqueController {

    /** Attribut de session portant l'aller-retour en cours. */
    static final String ALLER_RETOUR = "telesoin.identite-numerique.aller-retour";

    private final SeConnecterParIdentiteNumerique seConnecter;
    private final ActiverParIdentiteNumerique activer;
    private final EtablirLaSessionHttp etablir;
    private final FreinDesTentatives frein;
    private final Retours retours;

    /** Les pages de l'interface où la personne revient, selon l'aller-retour. */
    public record Retours(String connexion, String activation) {
    }

    public IdentiteNumeriqueController(SeConnecterParIdentiteNumerique seConnecter,
                                       ActiverParIdentiteNumerique activer, EtablirLaSessionHttp etablir,
                                       FreinDesTentatives frein,
                                       @Value("${telesoin.federation.retour-application:/connexion}") String connexion,
                                       @Value("${telesoin.identite-numerique.retour-activation:/activation}")
                                       String activation) {
        this.seConnecter = seConnecter;
        this.activer = activer;
        this.etablir = etablir;
        this.frein = frein;
        this.retours = new Retours(connexion, activation);
    }

    public record VueOffre(String etablissement, String libelle) {
    }

    public record VueDepart(String adresse) {
    }

    /** Le jeton du lien, le code de remise et la date de naissance : la preuve de l'invitation, sans mot de passe. */
    public record DemandeDActivation(@NotBlank @Size(max = 64) String jeton, @Size(max = 32) String code,
                                     @NotNull LocalDate dateDeNaissance) {

        /** Masqué : ni jeton ni code dans un journal. */
        @Override
        public String toString() {
            return "DemandeDActivation[masquée]";
        }
    }

    /** Les établissements qui offrent l'identité numérique : ce que portent leurs boutons, rien d'un compte. */
    @GetMapping("/api/session/identite-numerique")
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public List<VueOffre> offres() {
        return seConnecter.offres().stream().map(offre -> new VueOffre(offre.etablissement(), offre.libelle()))
                .toList();
    }

    /** Départ de la connexion : la demande (état, nonce, vérificateur PKCE) reste côté serveur. */
    @GetMapping("/api/session/identite-numerique/depart")
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public VueDepart partir(HttpServletRequest requete, @RequestParam String etablissement) {
        frein.exiger(requete.getRemoteAddr(), null);
        SeConnecterParIdentiteNumerique.Depart depart = seConnecter.commencer(etablissement);
        requete.getSession(true).setAttribute(ALLER_RETOUR, AllerRetour.connexion(depart.demande()));
        return new VueDepart(depart.adresse());
    }

    /**
     * Départ de l'activation : la preuve de l'invitation est vérifiée sans être consommée, et seule l'empreinte du
     * jeton est retenue. Freiné par adresse et par jeton, comme l'activation par mot de passe.
     */
    @PostMapping("/api/activation/identite-numerique")
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public VueDepart activer(HttpServletRequest requete, @Valid @RequestBody DemandeDActivation demande) {
        frein.exiger(requete.getRemoteAddr(),
                "activation:" + EmpreinteDeSecret.de(demande.jeton().strip()).hexadecimal());
        ActiverParIdentiteNumerique.Depart depart = activer.commencer(new ActiverParIdentiteNumerique.Preuve(
                demande.jeton(), demande.code(), demande.dateDeNaissance()));
        requete.getSession(true).setAttribute(ALLER_RETOUR, AllerRetour.activation(depart.enCours()));
        return new VueDepart(depart.adresse());
    }

    /** Retour du fournisseur citoyen — une redirection, pas un appel de l'interface. */
    @GetMapping("/api/session/identite-numerique/retour")
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public ResponseEntity<Void> revenir(HttpServletRequest requete, HttpServletResponse reponse,
                                        @RequestParam(required = false) String code,
                                        @RequestParam(required = false) String state) {
        frein.exiger(requete.getRemoteAddr(), null);
        HttpSession session = requete.getSession(false);
        AllerRetour allerRetour = session != null
                && session.getAttribute(ALLER_RETOUR) instanceof AllerRetour retenu ? retenu : null;
        if (session != null) {
            session.removeAttribute(ALLER_RETOUR);
        }
        if (allerRetour != null && allerRetour.empreinteDuJeton() != null) {
            return achevementDeLActivation(code, state, allerRetour);
        }
        return achevementDeLaConnexion(requete, reponse, code, state,
                allerRetour == null ? null : allerRetour.demande());
    }

    private ResponseEntity<Void> achevementDeLActivation(String code, String state, AllerRetour allerRetour) {
        try {
            activer.achever(code, state, new ActiverParIdentiteNumerique.EnCours(
                    new EmpreinteDeSecret(allerRetour.empreinteDuJeton()), allerRetour.demande()));
            return vers(retours.activation(), "activee");
        } catch (GarantieDIdentiteInsuffisante insuffisante) {
            return vers(retours.activation(), "garantie-insuffisante");
        } catch (IdentiteNumeriqueDejaLiee dejaLiee) {
            return vers(retours.activation(), "deja-liee");
        } catch (IdentiteNumeriqueNonOfferte nonOfferte) {
            return vers(retours.activation(), "non-offerte");
        } catch (AccesRefuse | RegleMetierViolee refus) {
            return vers(retours.activation(), "refus");
        }
    }

    private ResponseEntity<Void> achevementDeLaConnexion(HttpServletRequest requete, HttpServletResponse reponse,
                                                         String code, String state, DemandeDeFederation demande) {
        SeConnecterParIdentiteNumerique.Achevement fin;
        try {
            fin = seConnecter.achever(code, state, demande);
        } catch (GarantieDIdentiteInsuffisante insuffisante) {
            return vers(retours.connexion(), "garantie-insuffisante");
        } catch (IdentiteNumeriqueNonLiee nonLiee) {
            return vers(retours.connexion(), "non-liee");
        } catch (AccesRefuse refus) {
            return vers(retours.connexion(), "refus");
        }
        etablir.renouveler(requete);
        OuvrirUneSession.PremiereEtape etape = fin.etape();
        if (etape.secondFacteurExige()) {
            requete.getSession(true).setAttribute(EtablirLaSessionHttp.COMPTE_EN_ATTENTE, etape.identifiantCompte());
            return vers(retours.connexion(), "second-facteur");
        }
        try {
            etablir.deposer(requete, reponse, etape.session());
        } catch (AccesVhpRefuse ferme) {
            return vers(retours.connexion(), ferme.issue());
        }
        return vers(retours.connexion(), "ok");
    }

    private static ResponseEntity<Void> vers(String page, String issue) {
        String separateur = page.contains("?") ? "&" : "?";
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(page + separateur + "identite-numerique=" + issue)).build();
    }

    /**
     * L'aller-retour, sous une forme que le conteneur peut sérialiser avec la session (ADR-0049) : la demande, et pour
     * une activation l'empreinte du jeton — jamais le jeton, ni le code.
     */
    record AllerRetour(String etablissement, String etat, String nonce, String verificateur, Instant creeeA,
                       String empreinteDuJeton) implements Serializable {

        static AllerRetour connexion(DemandeDeFederation demande) {
            return new AllerRetour(demande.etablissement().code(), demande.etat(), demande.nonce(),
                    demande.verificateur(), demande.creeeA(), null);
        }

        static AllerRetour activation(ActiverParIdentiteNumerique.EnCours enCours) {
            DemandeDeFederation demande = enCours.demande();
            return new AllerRetour(demande.etablissement().code(), demande.etat(), demande.nonce(),
                    demande.verificateur(), demande.creeeA(), enCours.jeton().hexadecimal());
        }

        DemandeDeFederation demande() {
            return new DemandeDeFederation(new IdentifiantEtablissement(etablissement), etat, nonce, verificateur,
                    Invite.CONNEXION, creeeA, null);
        }
    }
}
