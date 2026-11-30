package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.consentement.GererConsentements;
import ca.vinaitsolution.telesoin.application.suivi.GererEpisodeSuivi;
import ca.vinaitsolution.telesoin.application.suivi.OuvrirUnePriseEnCharge;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Cycle de vie du suivi et consentements donnés à des tiers.
 *
 * <p>Ces opérations manquaient : les onze états de la section 17.4 et l'objet consentement
 * existaient dans le domaine, mais aucun chemin ne permettait de les atteindre. Un suivi ne pouvait
 * donc être ni suspendu ni clos, et un proche aidant ne pouvait être habilité.
 */
@RestController
@RequestMapping("/api/suivis")
public class SuiviController {

    private final GererEpisodeSuivi gererEpisodeSuivi;
    private final OuvrirUnePriseEnCharge ouvrirUnePriseEnCharge;
    private final GererConsentements gererConsentements;
    private final FournisseurContexte fournisseurContexte;

    public SuiviController(GererEpisodeSuivi gererEpisodeSuivi,
                           OuvrirUnePriseEnCharge ouvrirUnePriseEnCharge,
                           GererConsentements gererConsentements,
                           FournisseurContexte fournisseurContexte) {
        this.gererEpisodeSuivi = gererEpisodeSuivi;
        this.ouvrirUnePriseEnCharge = ouvrirUnePriseEnCharge;
        this.gererConsentements = gererConsentements;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** L'équipe responsable d'une prise en charge sans télésurveillance (ADR-0166). */
    public record DemandePriseEnCharge(@NotNull UUID equipe) {
    }

    /** Une prise en charge ouverte : l'identifiant de son épisode. */
    public record PriseEnChargeOuverte(UUID episode) {
    }

    @PostMapping("/{identifiantUsager}/prise-en-charge")
    @ResponseStatus(HttpStatus.CREATED)
    public PriseEnChargeOuverte ouvrirUnePriseEnCharge(HttpServletRequest requete, @PathVariable UUID identifiantUsager,
                                                       @Valid @RequestBody DemandePriseEnCharge demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return new PriseEnChargeOuverte(ouvrirUnePriseEnCharge.executer(contexte,
                new IdentifiantUsager(identifiantUsager), new IdentifiantEquipe(demande.equipe())));
    }

    public record DemandeSuspension(@NotBlank String motif) {
    }

    public record DemandeCloture(@NotNull EtatSuivi motif, String note) {
    }

    /** {@code typeBeneficiaire} : identifiant d'une valeur active du référentiel « type-de-beneficiaire ». */
    public record DemandeConsentement(@NotBlank String beneficiaire,
                                      @NotNull UUID typeBeneficiaire,
                                      boolean consultationMesures, boolean saisieMesures,
                                      boolean receptionNotifications) {
    }

    public record DemandeRevocation(@NotBlank String motif) {
    }

    @PostMapping("/{identifiantUsager}/suspension")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void suspendre(HttpServletRequest requete, @PathVariable UUID identifiantUsager,
                          @Valid @RequestBody DemandeSuspension demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        gererEpisodeSuivi.suspendre(contexte, new IdentifiantUsager(identifiantUsager), demande.motif());
    }

    @PostMapping("/{identifiantUsager}/reactivation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reactiver(HttpServletRequest requete, @PathVariable UUID identifiantUsager) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        gererEpisodeSuivi.reactiver(contexte, new IdentifiantUsager(identifiantUsager));
    }

    @PostMapping("/{identifiantUsager}/cloture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clore(HttpServletRequest requete, @PathVariable UUID identifiantUsager,
                      @Valid @RequestBody DemandeCloture demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        gererEpisodeSuivi.clore(contexte, new IdentifiantUsager(identifiantUsager), demande.motif(),
                demande.note());
    }

    @GetMapping("/{identifiantUsager}/consentements")
    public List<GererConsentements.VueConsentement> consentements(HttpServletRequest requete,
                                                                   @PathVariable UUID identifiantUsager) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return gererConsentements.lister(contexte, new IdentifiantUsager(identifiantUsager));
    }

    @PostMapping("/{identifiantUsager}/consentements")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse accorder(HttpServletRequest requete,
                                                   @PathVariable UUID identifiantUsager,
                                                   @Valid @RequestBody DemandeConsentement demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);

        UUID identifiant = gererConsentements.accorder(contexte, new GererConsentements.CommandeOctroi(
                new IdentifiantUsager(identifiantUsager),
                demande.beneficiaire(),
                demande.typeBeneficiaire(),
                new PorteeConsentement(demande.consultationMesures(), demande.saisieMesures(),
                        demande.receptionNotifications())));

        return new EspaceUsagerController.Accuse(identifiant.toString(), "Consentement enregistré.");
    }

    @DeleteMapping("/consentements/{identifiantConsentement}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoquer(HttpServletRequest requete, @PathVariable UUID identifiantConsentement,
                         @Valid @RequestBody DemandeRevocation demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        gererConsentements.revoquer(contexte, identifiantConsentement, demande.motif());
    }

    /**
     * Retrait d'un accès par l'usager lui-même.
     *
     * <p>Doublon délibéré du point d'entrée précédent, en POST. Un navigateur envoie mal un corps
     * de requête avec DELETE — plusieurs relais le suppriment purement et simplement —, et le motif
     * du retrait ferait alors défaut. Plutôt que de rendre le motif facultatif, ce qui priverait le
     * dossier de la raison du retrait, la même opération est offerte sur un verbe qui transporte
     * son corps sans discussion.
     */
    @PostMapping("/consentements/{identifiantConsentement}/revocation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(HttpServletRequest requete, @PathVariable UUID identifiantConsentement,
                        @Valid @RequestBody DemandeRevocation demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        gererConsentements.revoquer(contexte, identifiantConsentement, demande.motif());
    }
}
