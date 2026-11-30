package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.interpretation.ConsulterLesSyntheses;
import ca.vinaitsolution.telesoin.application.interpretation.GererLeConsentementALAide;
import ca.vinaitsolution.telesoin.application.interpretation.InterpreterLeDossier;
import ca.vinaitsolution.telesoin.application.interpretation.RetenirUneRecommandation;
import ca.vinaitsolution.telesoin.application.interpretation.StatuerUneSynthese;
import ca.vinaitsolution.telesoin.domain.interpretation.RevueProfessionnelle;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Aide à l'interprétation, côté personnel soignant : demander une lecture, la consulter, la statuer.
 *
 * <p>Aucune garde de rôle sur la classe (DYN-09) : chaque lecture et chaque revue décide dans son cas
 * d'utilisation, par permission ({@code telesurveillance.interpretations.consulter}, {@code .statuer})
 * puis par portée d'équipe ({@code PorteeDuDossier}). Une garde « intervenant ou pilotage » ici
 * aurait refusé à un rôle personnalisé la file que son menu lui offre. La demande d'une lecture reste
 * un acte de soin du rôle codé, que la porte des dossiers et le domaine jugent; le consentement à
 * l'aide garde sa propre garde, qui reprend la règle de son cas d'utilisation.
 */
@RestController
@RequestMapping("/api")
@Validated
public class InterpretationController {

    private final InterpreterLeDossier interpreterLeDossier;
    private final ConsulterLesSyntheses consulterLesSyntheses;
    private final StatuerUneSynthese statuerUneSynthese;
    private final RetenirUneRecommandation retenirUneRecommandation;
    private final GererLeConsentementALAide gererLeConsentement;
    private final FournisseurContexte fournisseurContexte;

    public InterpretationController(InterpreterLeDossier interpreterLeDossier,
                                    ConsulterLesSyntheses consulterLesSyntheses,
                                    StatuerUneSynthese statuerUneSynthese,
                                    RetenirUneRecommandation retenirUneRecommandation,
                                    GererLeConsentementALAide gererLeConsentement,
                                    FournisseurContexte fournisseurContexte) {
        this.interpreterLeDossier = interpreterLeDossier;
        this.consulterLesSyntheses = consulterLesSyntheses;
        this.statuerUneSynthese = statuerUneSynthese;
        this.retenirUneRecommandation = retenirUneRecommandation;
        this.gererLeConsentement = gererLeConsentement;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeLecture(
            Integer joursDeFenetre,

            @Size(max = 300, message = "Le motif de la demande est trop long.")
            String motif) {
    }

    public record DemandeConsentement(
            boolean accorde,
            boolean autoriseLeRedacteurDistant,

            @Size(max = 512, message = "La note est trop longue.")
            String note) {
    }

    public record DemandeRevue(
            @NotNull(message = "Indiquez si vous validez, corrigez ou écartez cette lecture.")
            RevueProfessionnelle.Statut statut,

            @Size(max = 2000, message = "Le commentaire est trop long.")
            String commentaire) {
    }

    @PostMapping("/usagers/{identifiantUsager}/interpretation")
    @ResponseStatus(HttpStatus.CREATED)
    public ConsulterLesSyntheses.VueSynthese demander(
            HttpServletRequest requete,
            @PathVariable UUID identifiantUsager,
            @Valid @RequestBody(required = false) DemandeLecture demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        int jours = demande == null || demande.joursDeFenetre() == null ? 0 : demande.joursDeFenetre();

        SyntheseClinique synthese = interpreterLeDossier.executer(contexte,
                new InterpreterLeDossier.Commande(new IdentifiantUsager(identifiantUsager),
                        SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, jours,
                        demande == null ? null : demande.motif()));

        return consulterLesSyntheses.parIdentifiant(contexte, synthese.identifiant());
    }

    @GetMapping("/usagers/{identifiantUsager}/interpretations")
    public List<ConsulterLesSyntheses.VueSynthese> duDossier(
            HttpServletRequest requete,
            @PathVariable UUID identifiantUsager,
            @RequestParam(required = false) Integer limite) {
        return consulterLesSyntheses.deLUsager(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(identifiantUsager), limite);
    }

    @GetMapping("/interpretations/en-attente")
    public List<ConsulterLesSyntheses.VueSynthese> enAttente(
            HttpServletRequest requete, @RequestParam(required = false) Integer limite) {
        return consulterLesSyntheses.enAttenteDeRevue(fournisseurContexte.depuis(requete), limite);
    }

    @GetMapping("/interpretations/{identifiant}")
    public ConsulterLesSyntheses.VueSynthese une(HttpServletRequest requete,
                                                 @PathVariable UUID identifiant) {
        return consulterLesSyntheses.parIdentifiant(fournisseurContexte.depuis(requete), identifiant);
    }

    /**
     * Consigne la décision de l'usager sur l'aide automatisée.
     *
     * <p>Réservé au transport à l'intervenant et à l'agent d'inscription ; l'usager passe par son
     * propre espace. Consentir pour soi-même et recueillir le consentement d'autrui ne sont pas la
     * même opération, et les servir depuis la même adresse rendrait la trace ambiguë.
     */
    @PostMapping("/usagers/{identifiantUsager}/consentement-aide")
    @PreAuthorize("hasAnyAuthority('ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION')")
    public GererLeConsentementALAide.Decision consentir(
            HttpServletRequest requete,
            @PathVariable UUID identifiantUsager,
            @Valid @RequestBody DemandeConsentement demande) {
        return gererLeConsentement.decider(fournisseurContexte.depuis(requete),
                new GererLeConsentementALAide.Commande(new IdentifiantUsager(identifiantUsager),
                        demande.accorde(), demande.autoriseLeRedacteurDistant(), demande.note()));
    }

    /*
     * Lire la décision de consentement est réservé au soin et à l'inscription, comme la recueillir.
     *
     * Le pilotage clinique en est écarté, et le domaine dit pourquoi : c'est une décision de la
     * personne sur le traitement de ses renseignements de santé, non une donnée de pilotage.
     * L'autorisation de transport reproduit ici la règle du cas d'utilisation plutôt que de
     * l'élargir — sans quoi la porte laisserait passer ce que le domaine refuse ensuite, et
     * l'écran afficherait un refus là où il aurait dû ne rien demander.
     */
    @GetMapping("/usagers/{identifiantUsager}/consentement-aide")
    @PreAuthorize("hasAnyAuthority('ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION')")
    public GererLeConsentementALAide.Decision consentement(HttpServletRequest requete,
                                                           @PathVariable UUID identifiantUsager) {
        return gererLeConsentement.consulter(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(identifiantUsager));
    }

    /**
     * Retient une suite proposée et l'ouvre en tâche.
     *
     * <p>Une proposition à la fois, et à son nom : c'est le geste que le domaine autorise, et il n'a
     * lieu que sur une lecture déjà relue.
     */
    @PostMapping("/interpretations/{identifiant}/recommandations/{rang}/retenir")
    @ResponseStatus(HttpStatus.CREATED)
    public RetenirUneRecommandation.Resultat retenir(HttpServletRequest requete,
                                                     @PathVariable UUID identifiant,
                                                     @PathVariable int rang) {
        return retenirUneRecommandation.executer(fournisseurContexte.depuis(requete),
                new RetenirUneRecommandation.Commande(identifiant, rang));
    }

    @PostMapping("/interpretations/{identifiant}/revue")
    public ConsulterLesSyntheses.VueSynthese statuer(HttpServletRequest requete,
                                                     @PathVariable UUID identifiant,
                                                     @Valid @RequestBody DemandeRevue demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        statuerUneSynthese.executer(contexte, new StatuerUneSynthese.Commande(identifiant,
                demande.statut(), demande.commentaire()));
        return consulterLesSyntheses.parIdentifiant(contexte, identifiant);
    }
}
