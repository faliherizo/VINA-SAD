package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.EnrolerLeSecondFacteurALActivation;
import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.identite.GererLeSecondFacteur;
import ca.vinaitsolution.telesoin.application.usager.ActiverLeCompteDuPortail;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Activation du compte du portail par l'usager ou son proche (US-643, ADR-0244) : publique, comme l'ouverture de
 * session — la personne n'a pas encore de compte. Ce qui l'autorise est le jeton du lien, le code de remise et la date de
 * naissance de la fiche, vérifiés par le cas d'utilisation; tout refus y est le même.
 *
 * <p>Hors cloisonnement, pour le motif de l'authentification : c'est le jeton qui fait connaître l'établissement, et le
 * compte s'ouvre ensuite sous cet établissement seul. Les essais sont freinés par adresse et par jeton (devis 18.14),
 * le jeton n'étant compté que par son empreinte.
 *
 * <p>Réussie, l'activation retient le compte ouvert dans la session HTTP pendant {@link #DUREE_DE_L_ENROLEMENT}, pour la
 * seule inscription de son second facteur : le navigateur ne désigne jamais le compte, et cette session n'ouvre rien
 * d'autre (ADR-0025).
 */
@RestController
@RequestMapping("/api/activation")
public class ActivationController {

    /** Le compte tout juste ouvert, retenu le temps d'enrôler son second facteur. */
    static final String COMPTE_EN_ACTIVATION = "telesoin.activation.compte";

    /** Une session d'activation courte, comme la session d'enrôlement (ADR-0025, étude § 4). */
    static final Duration DUREE_DE_L_ENROLEMENT = Duration.ofMinutes(15);

    private final ActiverLeCompteDuPortail activation;
    private final EnrolerLeSecondFacteurALActivation enrolement;
    private final FreinDesTentatives frein;
    private final Clock horloge;

    public ActivationController(ActiverLeCompteDuPortail activation, EnrolerLeSecondFacteurALActivation enrolement,
                                FreinDesTentatives frein, Clock horloge) {
        this.activation = activation;
        this.enrolement = enrolement;
        this.frein = frein;
        this.horloge = horloge;
    }

    /**
     * Le lien, le code de remise, la date de naissance et le mot de passe choisi. Le code peut manquer : l'invitation
     * venue d'une demande de l'usager n'en a aucun (US-650); pour toute autre, un code vide est simplement faux.
     */
    public record DemandeDActivation(@NotBlank @Size(max = 64) String jeton, @Size(max = 32) String code,
                                     @NotNull LocalDate dateDeNaissance,
                                     @NotBlank @Size(max = 256) String motDePasse) {

        /** Masqué : ni jeton, ni code, ni mot de passe dans un journal. */
        @Override
        public String toString() {
            return "DemandeDActivation[masquée]";
        }
    }

    /**
     * Le compte ouvert : l'identifiant attribué, à montrer et à retenir, sa nature ({@code USAGER}, {@code PROCHE}) et
     * le second facteur, {@code IMPOSE} ou {@code PROPOSE}; {@code INSCRIT} pour un compte repris par une invitation
     * réémise (US-645) qui a déjà le sien : aucune session d'enrôlement ne s'ouvre alors.
     */
    public record VueActivation(String identifiant, String nature, String secondFacteur) {
    }

    public record DemandeConfirmation(@NotBlank @Size(max = 32) String code) {
    }

    /** Sérialisable : la session HTTP peut être partagée entre instances (ADR-0049). */
    record CompteEnActivation(String compte, Instant jusqua) implements Serializable {
    }

    @PostMapping
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public VueActivation activer(HttpServletRequest requete, @Valid @RequestBody DemandeDActivation demande) {
        frein.exiger(requete.getRemoteAddr(), "activation:" + EmpreinteDeSecret.de(demande.jeton().strip()).hexadecimal());
        ActiverLeCompteDuPortail.CompteActive compte = activation.activer(new ActiverLeCompteDuPortail.Demande(
                demande.jeton(), demande.code(), demande.dateDeNaissance(), demande.motDePasse()));
        if (compte.secondFacteurInscrit()) {
            return new VueActivation(compte.identifiant(), compte.nature().name(), "INSCRIT");
        }
        retenir(requete, compte.identifiant());
        return new VueActivation(compte.identifiant(), compte.nature().name(),
                compte.secondFacteurImpose() ? "IMPOSE" : "PROPOSE");
    }

    /** Amorce le second facteur du compte tout juste ouvert : le secret, montré une seule fois. */
    @PostMapping("/second-facteur")
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public GererLeSecondFacteur.Amorce amorcer(HttpServletRequest requete) {
        return enrolement.amorcer(compteEnActivation(requete));
    }

    /** Confirme le second facteur par un premier code, rend les codes de secours et clôt la session d'activation. */
    @PostMapping("/second-facteur/confirmation")
    @HorsCloisonnement(MotifDeContournement.AUTHENTIFICATION)
    public List<String> confirmer(HttpServletRequest requete, @Valid @RequestBody DemandeConfirmation demande) {
        String compte = compteEnActivation(requete);
        frein.exiger(requete.getRemoteAddr(), compte);
        List<String> codesDeSecours = enrolement.confirmer(compte, demande.code());
        requete.getSession(false).removeAttribute(COMPTE_EN_ACTIVATION);
        return codesDeSecours;
    }

    /** Un identifiant de session d'avant l'activation ne lui survit pas (fixation de session). */
    private void retenir(HttpServletRequest requete, String compte) {
        if (requete.getSession(false) != null) {
            requete.changeSessionId();
        }
        requete.getSession(true).setAttribute(COMPTE_EN_ACTIVATION,
                new CompteEnActivation(compte, horloge.instant().plus(DUREE_DE_L_ENROLEMENT)));
    }

    private String compteEnActivation(HttpServletRequest requete) {
        HttpSession session = requete.getSession(false);
        Object retenu = session == null ? null : session.getAttribute(COMPTE_EN_ACTIVATION);
        if (retenu instanceof CompteEnActivation enCours && horloge.instant().isBefore(enCours.jusqua())) {
            return enCours.compte();
        }
        throw new AccesRefuse("refus.application.identite.aucune-activation-en-cours",
                "Aucune activation en cours. Reprenez depuis le lien reçu.");
    }
}
