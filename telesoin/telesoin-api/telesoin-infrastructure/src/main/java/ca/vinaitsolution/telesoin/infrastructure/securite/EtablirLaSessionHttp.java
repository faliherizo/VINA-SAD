package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * Pose l'identité dans la session HTTP — un seul endroit, pour deux portes d'entrée.
 *
 * <p>Le mot de passe et la fédération aboutissent au même geste : renouveler la session, puis y
 * déposer l'identité. Écrire ce geste deux fois aurait fini par faire diverger les deux portes, et
 * la seconde aurait oublié le renouvellement — c'est-à-dire la protection contre la fixation de
 * session, celle qui ne se voit jamais tant qu'elle manque.
 */
@Component
public class EtablirLaSessionHttp {

    /**
     * Attribut de session portant le compte authentifié mais non encore confirmé.
     *
     * <p>Déclaré ici, et non dans chaque contrôleur : le mot de passe l'écrit, la fédération
     * l'écrit, la seconde étape le lit. Trois copies d'une même chaîne de caractères, et la
     * seconde étape ne trouverait plus rien à l'une des deux portes — sans erreur, sans trace,
     * juste une connexion qui « recommence depuis le début ».
     */
    public static final String COMPTE_EN_ATTENTE = "telesoin.second-facteur.compte";

    /** Marque d'une session dont l'identité a été déposée par une connexion, non par un en-tête. */
    static final String OUVERTE_PAR_CONNEXION = "telesoin.session.ouverte-par-connexion";

    /**
     * Dépôt du contexte de sécurité.
     *
     * <p>Explicite : depuis Spring Security 6, le contexte n'est plus enregistré automatiquement à
     * la fin de la requête. Le poser dans {@code SecurityContextHolder} sans l'enregistrer ici
     * authentifierait la requête courante et aucune autre.
     */
    private final SecurityContextRepository depotDeContexte =
            new HttpSessionSecurityContextRepository();

    private final GardeDuModuleVhp garde;
    private final JournalDesAuthentifications journal;

    /** Sans plateforme VHP : aucun établissement n'est contrôlé. */
    public EtablirLaSessionHttp() {
        this(GardeDuModuleVhp.eteinte(), null);
    }

    @Autowired
    public EtablirLaSessionHttp(GardeDuModuleVhp garde, JournalDesAuthentifications journal) {
        this.garde = garde;
        this.journal = journal;
    }

    /**
     * Renouvelle l'identifiant de session.
     *
     * <p>Un identifiant obtenu avant l'authentification ne doit pas y survivre : sans cela, faire
     * visiter un lien porteur d'un identifiant choisi suffirait à hériter ensuite de la session de
     * sa victime.
     */
    public void renouveler(HttpServletRequest requete) {
        HttpSession ancienne = requete.getSession(false);
        if (ancienne != null) {
            ancienne.invalidate();
        }
        requete.getSession(true);
    }

    /**
     * Dépose l'identité, si la plateforme VHP ouvre le module SAD à son établissement (US-639, ADR-0271) : refuser ici
     * le dit à l'écran de connexion, plutôt que d'ouvrir une session dont chaque requête serait refusée.
     *
     * @throws AccesVhpRefuse si l'établissement relève de VHP et que le module ne lui est pas ouvert; rien n'est déposé
     */
    public void deposer(HttpServletRequest requete, HttpServletResponse reponse,
                        OuvrirUneSession.SessionOuverte session) {
        Set<Role> roles = EnumSet.noneOf(Role.class);
        session.roles().forEach(code -> roles.add(Role.valueOf(code)));

        UtilisateurTelesoin utilisateur = new UtilisateurTelesoin(session.identifiant(),
                new IdentifiantEtablissement(session.etablissement()), roles,
                session.nomAffichage(), session.identiteDuCompte());
        exigerLeModuleOuvert(utilisateur, session.identifiantDeConnexion());

        SecurityContext contexte = SecurityContextHolder.createEmptyContext();
        contexte.setAuthentication(new UsernamePasswordAuthenticationToken(utilisateur, null,
                utilisateur.autorites()));
        SecurityContextHolder.setContext(contexte);
        depotDeContexte.saveContext(contexte, requete, reponse);
        HttpSession ouverte = requete.getSession(true);
        ouverte.setAttribute(OUVERTE_PAR_CONNEXION, Boolean.TRUE);
        encadrer(ouverte, session);
    }

    private void exigerLeModuleOuvert(UtilisateurTelesoin utilisateur, String compte) {
        try {
            garde.exigerOuvert(utilisateur.etablissement(), utilisateur.roles());
        } catch (AccesVhpRefuse ferme) {
            journal.refus(utilisateur.etablissement(), compte, ferme.code());
            throw ferme;
        }
    }

    /*
     * Cadre de la session (devis 18.7, 18.9, 18.14; ADR-0025), en attributs simples : la session
     * doit rester sérialisable si elle est un jour partagée entre instances.
     */
    static final String COMPTE_DE_CONNEXION = "telesoin.session.compte";
    static final String NOM_DE_L_ETABLISSEMENT = "telesoin.session.nom-etablissement";
    static final String INACTIVITE = "telesoin.session.inactivite-secondes";
    static final String FENETRE_DE_REAUTHENTIFICATION = "telesoin.session.reauthentification-secondes";
    static final String AUTHENTIFIEE_A = "telesoin.session.authentifiee-a";
    static final String DERNIERE_ACTIVITE = "telesoin.session.derniere-activite";
    static final String VALABLE_JUSQUA = "telesoin.session.valable-jusqua";
    static final String ETABLISSEMENT_FEDERATION = "telesoin.session.etablissement-federation";
    static final String SECOND_FACTEUR_A_ENROLER = "telesoin.session.second-facteur-a-enroler";

    private static void encadrer(HttpSession session, OuvrirUneSession.SessionOuverte ouverte) {
        OuvrirUneSession.Cadre cadre = ouverte.cadre();
        session.setAttribute(COMPTE_DE_CONNEXION, ouverte.identifiantDeConnexion());
        session.setAttribute(NOM_DE_L_ETABLISSEMENT, ouverte.nomEtablissement());
        session.setAttribute(INACTIVITE, cadre.inactivite().toSeconds());
        session.setAttribute(FENETRE_DE_REAUTHENTIFICATION, cadre.fenetreDeReauthentification().toSeconds());
        session.setAttribute(AUTHENTIFIEE_A, cadre.authentifieeA());
        session.setAttribute(DERNIERE_ACTIVITE, cadre.authentifieeA());
        session.setAttribute(VALABLE_JUSQUA, cadre.valableJusqua());
        session.setAttribute(ETABLISSEMENT_FEDERATION, cadre.etablissementFederation());
        session.setAttribute(SECOND_FACTEUR_A_ENROLER, cadre.secondFacteurAEnroler());
    }

    /**
     * Connexion institutionnelle en attente du second facteur local : l'établissement du
     * fournisseur et l'échéance de revalidation, à reporter sur la session une fois le code vérifié.
     */
    public static final String FEDERATION_EN_ATTENTE = "telesoin.federation.en-attente";

    /** Sérialisable : la session peut être conservée par le conteneur entre deux redémarrages. */
    public record FederationEnAttente(String etablissement, Instant valableJusqua) implements java.io.Serializable {
    }

    /** Une nouvelle preuve d'identité vient d'être faite : les actions sensibles redeviennent permises. */
    public static void constaterUneReauthentification(HttpSession session, Instant instant) {
        session.setAttribute(AUTHENTIFIEE_A, instant);
        session.setAttribute(METHODES, "");
    }

    /**
     * Les méthodes d'authentification de la dernière preuve d'identité (RFC 8176 : {@code pwd}, {@code otp}), telles
     * que Télésoin les a vérifiées lui-même, pour les attester à un fournisseur de signature (ADR-0126). Une preuve
     * faite chez un fournisseur d'identités n'en porte aucune : Télésoin n'en atteste que ce qu'il a vu.
     */
    static final String METHODES = "telesoin.session.methodes-d-authentification";

    /** Une preuve d'identité et ses méthodes; une chaîne, pour que la session reste sérialisable. */
    public static void constaterLesMethodes(HttpSession session, java.util.Set<String> methodes) {
        session.setAttribute(METHODES, String.join(" ", new java.util.TreeSet<>(methodes)));
    }

    /** La dernière preuve d'identité de la session et ses méthodes, si la session en a une. */
    public static java.util.Optional<ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification> preuve(
            HttpSession session) {
        if (session == null || !(session.getAttribute(AUTHENTIFIEE_A) instanceof Instant instant)) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification.lue(instant,
                session.getAttribute(METHODES) instanceof String methodes ? methodes : ""));
    }

    /** Le second facteur imposé est désormais actif : la session cesse d'être limitée à son enrôlement. */
    public static void constaterLEnrolement(HttpSession session) {
        if (session != null) {
            session.setAttribute(SECOND_FACTEUR_A_ENROLER, Boolean.FALSE);
        }
    }

    /** L'identifiant de connexion du compte de cette session, pour le réauthentifier. */
    public static Optional<String> compteDeConnexion(HttpSession session) {
        return session == null ? Optional.empty()
                : Optional.ofNullable((String) session.getAttribute(COMPTE_DE_CONNEXION));
    }

    /** Le nom de l'établissement lu à la connexion; absent d'une session d'en-têtes ou antérieure à cette lecture. */
    public static Optional<String> nomDeLEtablissement(HttpSession session) {
        return session == null ? Optional.empty()
                : Optional.ofNullable((String) session.getAttribute(NOM_DE_L_ETABLISSEMENT));
    }

    /** L'établissement dont le fournisseur a ouvert cette session, s'il y en a un. */
    public static Optional<String> etablissementFederation(HttpSession session) {
        return session == null ? Optional.empty()
                : Optional.ofNullable((String) session.getAttribute(ETABLISSEMENT_FEDERATION));
    }

    /** Le second facteur imposé reste-t-il à enrôler ? */
    public static boolean secondFacteurAEnroler(HttpSession session) {
        return session != null && Boolean.TRUE.equals(session.getAttribute(SECOND_FACTEUR_A_ENROLER));
    }

    /**
     * L'identité de cette session vient-elle d'une connexion — mot de passe ou fédération — et donc
     * d'un compte ?
     *
     * <p>Le contexte rangé en session ne suffit pas à le dire : en développement, la gestion de
     * session de Spring Security y range aussi l'identité des en-têtes, qui ne correspond à aucun
     * compte. La voie temps réel, qui relit le compte à chaque trame, refuserait alors toute identité
     * de développement. Seul ce geste-ci pose la marque.
     */
    public static Optional<UtilisateurTelesoin> identiteOuverteParConnexion(HttpSession session) {
        return session != null && Boolean.TRUE.equals(session.getAttribute(OUVERTE_PAR_CONNEXION))
                ? identiteDeposee(session)
                : Optional.empty();
    }

    /**
     * Relit l'identité déposée dans une session — et elle seule.
     *
     * <p>Le contexte courant de la requête ne convient pas à qui doit savoir <em>d'où</em> vient
     * l'identité. Les gardes qui relisent le compte s'appliquent à l'identité de session.
     */
    public static Optional<UtilisateurTelesoin> identiteDeposee(HttpSession session) {
        if (session == null || !(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
                instanceof SecurityContext contexte)) {
            return Optional.empty();
        }
        Authentication authentification = contexte.getAuthentication();
        return authentification != null && authentification.getPrincipal() instanceof UtilisateurTelesoin utilisateur
                ? Optional.of(utilisateur)
                : Optional.empty();
    }
}
