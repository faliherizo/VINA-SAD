package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.identite.GererLesComptes;
import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.domain.identite.ConnexionInstitutionnelleExigee;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import ca.vinaitsolution.telesoin.infrastructure.securite.FermetureDeSession;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ouverture, lecture et fermeture d'une session.
 *
 * <p>La session vit côté serveur ; le navigateur n'en porte que le témoin, {@code HttpOnly} et
 * {@code SameSite=Lax}. Rien de ce qui identifie l'utilisateur — ni son établissement, ni ses rôles
 * — n'est lisible ou modifiable par le script de la page : c'est tout l'intérêt, et c'est ce qui
 * manquait quand l'identité voyageait dans des en-têtes que n'importe qui pouvait écrire.
 *
 * <p>La session est <strong>renouvelée</strong> à l'ouverture : un identifiant de session obtenu
 * avant l'authentification ne doit pas survivre à celle-ci, sans quoi il suffirait de faire visiter
 * un lien porteur d'un identifiant choisi pour hériter ensuite de la session de sa victime.
 */
@RestController
@RequestMapping("/api/session")
public class SessionController {

    private final OuvrirUneSession ouvrirUneSession;
    private final GererLesComptes gererLesComptes;
    private final FournisseurContexte fournisseurContexte;

    /**
     * Renouvellement de session et dépôt de l'identité.
     *
     * <p>Partagé avec la connexion fédérée, délibérément : les deux portes aboutissent au même
     * geste, et deux copies auraient fini par diverger sur le renouvellement — la protection
     * contre la fixation de session, celle qui ne se voit jamais tant qu'elle manque.
     */
    private final EtablirLaSessionHttp etablir;

    /** Limitation de débit des tentatives (devis 18.14). */
    private final FreinDesTentatives frein;

    /** La déconnexion se consigne comme les autres fermetures de session (devis 18.13). */
    private final FermetureDeSession fermeture;

    /** Le refus de la plateforme VHP se dit ici comme ailleurs : même statut, même forme, même langue (ADR-0271). */
    private final GestionnaireErreurs erreurs;

    public SessionController(OuvrirUneSession ouvrirUneSession, GererLesComptes gererLesComptes,
                             FournisseurContexte fournisseurContexte,
                             EtablirLaSessionHttp etablir, FreinDesTentatives frein, FermetureDeSession fermeture,
                             GestionnaireErreurs erreurs) {
        this.ouvrirUneSession = ouvrirUneSession;
        this.gererLesComptes = gererLesComptes;
        this.fournisseurContexte = fournisseurContexte;
        this.etablir = etablir;
        this.frein = frein;
        this.fermeture = fermeture;
        this.erreurs = erreurs;
    }

    public record DemandeConnexion(@NotBlank String identifiant, @NotBlank String motDePasse) {
    }

    public record DemandeChangementDeMotDePasse(@NotBlank String ancien, @NotBlank String nouveau) {
    }

    /**
     * Ce que l'interface reçoit d'une session : jamais l'empreinte, jamais un jeton d'accès.
     *
     * <p>{@code jetonAntiRejeu} fait exception, et il faut dire pourquoi. Le jeton anti-rejeu (CSRF)
     * voyage déjà dans un témoin <strong>lisible par script</strong> — c'est ce que
     * {@code withHttpOnlyFalse} signifie —, et un navigateur le renvoie de lui-même parce que la
     * bibliothèque HTTP d'Angular sait le lire. Une application native, elle, ne le peut pas : son
     * bocal à témoins appartient à la pile réseau du système, non au code. Sans ce champ, chaque
     * envoi depuis le téléphone serait refusé, et l'application ne servirait qu'à lire.
     *
     * <p>Le rendre ici n'affaiblit rien. La protection anti-rejeu ne repose pas sur le secret du
     * jeton vis-à-vis du client légitime — il le connaît déjà — mais sur l'impossibilité, pour un
     * site tiers, de <em>lire</em> une réponse qui ne lui est pas destinée. Cette lecture exige une
     * session ouverte, et aucune origine étrangère n'est autorisée à en lire le corps.
     *
     * <p>{@code permissions} : celles que ses rôles d'établissement lui donnent (DYN-04), pour que
     * l'interface n'offre que les gestes que le serveur acceptera — un rôle personnalisé n'a aucun
     * rôle codé à montrer. {@code null} quand elles ne sont pas résolues : l'interface s'en remet
     * alors aux rôles de départ, comme le serveur. Elles n'ouvrent rien par elles-mêmes; chaque
     * adresse décide à nouveau.
     *
     * <p>{@code secondFacteurAEnroler} : le second facteur est imposé à ce compte et n'est pas encore
     * actif — l'interface conduit à son enrôlement, seule chose que la session permet (devis 18.5).
     * {@code etablissementFederation} : la session a été ouverte par le fournisseur de cet
     * établissement — c'est chez lui que se fait la réauthentification, non par un mot de passe.
     */
    public record VueSession(String identifiant, String nomAffichage, String etablissement,
                             String nomEtablissement, List<String> roles,
                             boolean motDePasseAChanger, String jetonAntiRejeu,
                             boolean secondFacteurExige, List<String> permissions,
                             boolean secondFacteurAEnroler, String etablissementFederation) {

        /**
         * Ce que rend la première étape quand un second facteur est exigé : presque rien.
         *
         * <p>Ni identifiant, ni nom, ni rôles, ni établissement. Les rendre « en attendant »
         * suffirait à contourner le facteur, puisqu'un appelant qui ignore la seconde étape
         * disposerait déjà de ce qu'il cherchait. Le jeton anti-rejeu, lui, est nécessaire : c'est
         * avec lui que la seconde étape sera soumise.
         */
        static VueSession enAttenteDeSecondFacteur(String jetonAntiRejeu) {
            return new VueSession(null, null, null, null, List.of(), false, jetonAntiRejeu, true, null, false,
                    null);
        }
    }

    /**
     * Jeton anti-rejeu de la requête courante, ou {@code null} lorsque la protection est désactivée.
     *
     * <p>Nulle en développement, où les en-têtes d'identité remplacent la session : le client n'a
     * alors rien à renvoyer, et prétendre le contraire lui ferait envoyer un en-tête vide.
     */
    private static String jetonAntiRejeu(HttpServletRequest requete) {
        Object jeton = requete.getAttribute(CsrfToken.class.getName());
        return jeton instanceof CsrfToken porteur ? porteur.getToken() : null;
    }

    @PostMapping
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public VueSession ouvrir(HttpServletRequest requete, HttpServletResponse reponse,
                             @Valid @RequestBody DemandeConnexion demande) {
        frein.exiger(requete.getRemoteAddr(), demande.identifiant());
        OuvrirUneSession.PremiereEtape etape = ouvrirUneSession.executer(
                new OuvrirUneSession.Identifiants(demande.identifiant(), demande.motDePasse()));

        // La session est renouvelée dès la première étape : c'est ce qui interdit de fixer
        // l'identifiant de session avant l'authentification, y compris pour l'attente ci-dessous.
        etablir.renouveler(requete);

        if (etape.secondFacteurExige()) {
            /*
             * Le compte est retenu dans la session HTTP, non rendu au navigateur.
             *
             * Un jeton confié au client aurait dû être signé, daté, révocable — tout un mécanisme
             * à écrire et à éprouver. La session, elle, expire déjà toute seule, ne sort pas du
             * serveur et se renouvelle à la promotion. Ce qui est rendu ici ne contient donc ni
             * nom, ni rôles, ni établissement : rien qui permette d'agir sans la seconde étape.
             */
            requete.getSession(true).setAttribute(EtablirLaSessionHttp.COMPTE_EN_ATTENTE, etape.identifiantCompte());
            return VueSession.enAttenteDeSecondFacteur(jetonAntiRejeu(requete));
        }

        etablir.deposer(requete, reponse, etape.session());
        EtablirLaSessionHttp.constaterLesMethodes(requete.getSession(), java.util.Set.of("pwd"));
        return vueDe(etape.session(), requete);
    }

    public record DemandeSecondFacteur(@NotBlank String code, boolean codeDeSecours) {
    }

    /**
     * Seconde étape : le code temporel, ou un code de secours.
     *
     * <p>Sans compte en attente, la demande est refusée sèchement plutôt qu'ignorée : arriver ici
     * sans avoir franchi la première étape n'est pas une erreur de manipulation, c'est une
     * tentative de sauter le mot de passe.
     */
    @PostMapping("/second-facteur")
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public VueSession confirmerLeSecondFacteur(HttpServletRequest requete,
                                               HttpServletResponse reponse,
                                               @Valid @RequestBody DemandeSecondFacteur demande) {
        HttpSession session = requete.getSession(false);
        Object compte = session == null ? null : session.getAttribute(EtablirLaSessionHttp.COMPTE_EN_ATTENTE);
        if (compte == null) {
            throw new AccesRefuse("refus.infrastructure.web.aucune-connexion-attente-reprenez-depuis-debut",
                    "Aucune connexion en attente. Reprenez depuis le début.");
        }
        frein.exiger(requete.getRemoteAddr(), compte.toString());

        OuvrirUneSession.SessionOuverte ouverte = ouvrirUneSession.acheverAvecLeSecondFacteur(
                compte.toString(), demande.code(), demande.codeDeSecours());
        // Une connexion institutionnelle en attente de son facteur local reste institutionnelle :
        // elle garde l'échéance de revalidation que le fournisseur lui a donnée.
        if (session.getAttribute(EtablirLaSessionHttp.FEDERATION_EN_ATTENTE)
                instanceof EtablirLaSessionHttp.FederationEnAttente federation) {
            ouverte = ouverte.institutionnelle(federation.etablissement(), federation.valableJusqua(), false);
        }

        // Renouvelée une seconde fois : l'identifiant sous lequel on attendait ne doit pas être
        // celui sous lequel on agit.
        etablir.renouveler(requete);
        etablir.deposer(requete, reponse, ouverte);
        // Ce que Télésoin a vérifié lui-même : le mot de passe d'une connexion locale, le code temporel (un code de
        // secours n'en est pas un); la connexion institutionnelle n'atteste que le code local.
        java.util.Set<String> methodes = new java.util.TreeSet<>();
        if (ouverte.cadre().etablissementFederation() == null) {
            methodes.add("pwd");
        }
        if (!demande.codeDeSecours()) {
            methodes.add("otp");
        }
        EtablirLaSessionHttp.constaterLesMethodes(requete.getSession(), methodes);
        return vueDe(ouverte, requete);
    }

    /** Appelée une fois l'identité déposée : le contexte courant est celui de la session ouverte. */
    private VueSession vueDe(OuvrirUneSession.SessionOuverte session, HttpServletRequest requete) {
        return new VueSession(session.identifiant(), session.nomAffichage(),
                session.etablissement(), session.nomEtablissement(), session.roles(),
                session.motDePasseAChanger(), jetonAntiRejeu(requete), false,
                permissionsDe(fournisseurContexte.courant()), session.cadre().secondFacteurAEnroler(),
                session.cadre().etablissementFederation());
    }

    public record DemandeReauthentification(@NotBlank String motDePasse, String code) {
    }

    /**
     * Réauthentification avant une action sensible (devis 18.9, 18.14).
     *
     * <p>Par mot de passe — et second facteur s'il est actif — pour une session ouverte ainsi. Une
     * session institutionnelle se réauthentifie chez son fournisseur
     * ({@code /api/session/federation/depart?invite=reauthentification}) : demander ici un mot de
     * passe local à qui n'est pas censé en gérer un contredirait 18.1.
     */
    @PostMapping("/reauthentification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reauthentifier(HttpServletRequest requete, @Valid @RequestBody DemandeReauthentification demande) {
        HttpSession session = requete.getSession(false);
        String compte = EtablirLaSessionHttp.identiteOuverteParConnexion(session)
                .flatMap(identite -> EtablirLaSessionHttp.compteDeConnexion(session))
                .orElseThrow(() -> new AccesRefuse("refus.infrastructure.web.aucune-session-reauthentifier",
                        "Aucune session à réauthentifier."));
        if (EtablirLaSessionHttp.etablissementFederation(session).isPresent()) {
            throw new AccesRefuse("refus.infrastructure.web.confirmez-votre-identite-aupres-service-identites-votre",
                    "Confirmez votre identité auprès du service d'identités de votre établissement.");
        }
        frein.exiger(requete.getRemoteAddr(), compte);
        OuvrirUneSession.PreuveDIdentite preuve = ouvrirUneSession.reauthentifierAvecLesMethodes(compte,
                demande.motDePasse(), demande.code());
        EtablirLaSessionHttp.constaterUneReauthentification(session, preuve.instant());
        EtablirLaSessionHttp.constaterLesMethodes(session, preuve.methodes());
    }

    private static List<String> permissionsDe(ContexteAutorisation contexte) {
        return contexte.permissionsResolues() ? contexte.permissions().stream().sorted().toList() : null;
    }

    /**
     * Session courante.
     *
     * <p>Interrogée au démarrage de l'interface : elle sait ainsi si l'utilisateur est déjà
     * connecté, sans conserver son identité dans le navigateur. C'est ce qui permet de ne rien
     * écrire d'exploitable dans le stockage local.
     */
    @GetMapping
    public VueSession courante(HttpServletRequest requete) {
        var contexte = fournisseurContexte.courant();
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
        String nomAffichage = authentification != null
                && authentification.getPrincipal() instanceof UtilisateurTelesoin utilisateur
                ? utilisateur.nomAffichage()
                : contexte.identifiantUtilisateur();

        HttpSession session = requete.getSession(false);
        return new VueSession(contexte.identifiantUtilisateur(), nomAffichage,
                contexte.etablissement().code(),
                EtablirLaSessionHttp.nomDeLEtablissement(session).orElse(contexte.etablissement().code()),
                contexte.roles().stream().map(Role::name).sorted().toList(), false,
                jetonAntiRejeu(requete), false, permissionsDe(contexte),
                EtablirLaSessionHttp.secondFacteurAEnroler(session),
                EtablirLaSessionHttp.etablissementFederation(session).orElse(null));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void fermer(HttpServletRequest requete) {
        fermeture.fermer(requete.getSession(false), FermetureDeSession.DECONNEXION);
    }

    /**
     * Changement de son propre mot de passe.
     *
     * <p>Placé ici plutôt que sur un contrôleur d'administration : ce n'est pas un acte
     * d'administration, c'est un acte de la personne elle-même, et l'ancien mot de passe en est la
     * preuve.
     */
    @PostMapping("/mot-de-passe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changerLeMotDePasse(HttpServletRequest requete,
                                    @Valid @RequestBody DemandeChangementDeMotDePasse demande) {
        gererLesComptes.changerSonMotDePasse(fournisseurContexte.depuis(requete),
                demande.ancien(), demande.nouveau());
    }

    /** Un refus d'authentification se présente comme tel, sans détail exploitable. */
    @org.springframework.web.bind.annotation.ExceptionHandler(AccesRefuse.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public java.util.Map<String, String> refus(AccesRefuse refus) {
        return java.util.Map.of("detail", refus.getMessage());
    }

    /**
     * Les créances sont bonnes, mais VHP n'ouvre pas le module à l'établissement (US-639) : le dire par un 401
     * enverrait la personne corriger un mot de passe juste.
     */
    @org.springframework.web.bind.annotation.ExceptionHandler(AccesVhpRefuse.class)
    public ResponseEntity<ProblemDetail> moduleVhpFerme(AccesVhpRefuse refus) {
        return erreurs.accesVhpRefuse(refus);
    }

    /**
     * La connexion institutionnelle est exigée : un code stable, pour que l'écran conduise au bouton
     * du fournisseur plutôt que d'afficher un échec de mot de passe.
     */
    @org.springframework.web.bind.annotation.ExceptionHandler(ConnexionInstitutionnelleExigee.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public java.util.Map<String, String> institutionnelleExigee(ConnexionInstitutionnelleExigee refus) {
        return java.util.Map.of("detail", refus.getMessage(), "code", "connexion-institutionnelle-exigee");
    }
}
