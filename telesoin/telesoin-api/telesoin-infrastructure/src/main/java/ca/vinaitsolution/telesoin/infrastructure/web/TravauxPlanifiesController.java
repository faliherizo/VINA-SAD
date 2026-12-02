package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.travaux.ConsulterLesExclusionsDeDisponibilite;
import ca.vinaitsolution.telesoin.application.travaux.PlanifierLesTravaux;
import ca.vinaitsolution.telesoin.application.travaux.VueFenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.ExclusionsDuMois;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Devis 14.8, 17.1 et 13.8 (US-586, ADR-0187) — fenêtres de travaux planifiés, inscrites et annulées par
 * l'exploitation; les minutes que le rapport de disponibilité d'un mois exclut. Sous {@code /api/exploitation} :
 * réservé au super-administrateur par la chaîne de sécurité comme par le cas d'utilisation.
 */
@RestController
@RequestMapping("/api/exploitation/travaux-planifies")
public class TravauxPlanifiesController {

    private final PlanifierLesTravaux travaux;
    private final ConsulterLesExclusionsDeDisponibilite exclusions;
    private final FournisseurContexte fournisseurContexte;

    public TravauxPlanifiesController(PlanifierLesTravaux travaux, ConsulterLesExclusionsDeDisponibilite exclusions,
                                      FournisseurContexte fournisseurContexte) {
        this.travaux = travaux;
        this.exclusions = exclusions;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * Une fenêtre telle que saisie.
     *
     * @param etablissements codes des établissements touchés; ignorés si les travaux touchent toute la plateforme
     * @param motifEnAnglais facultatif
     */
    public record DemandeDeFenetre(
            @NotNull EnvironnementDesTravaux environnement,
            @NotNull Instant debut,
            @NotNull Instant fin,
            boolean touteLaPlateforme,
            @Size(max = 200) Set<@NotBlank @Size(max = 32) String> etablissements,
            @NotBlank @Size(max = AnnonceDeTravaux.MOTIF_AU_PLUS) String motif,
            @Size(max = AnnonceDeTravaux.MOTIF_AU_PLUS) String motifEnAnglais,
            boolean urgente,
            boolean exclueDuCalcul) {

        PlanifierLesTravaux.Saisie versSaisie() {
            return new PlanifierLesTravaux.Saisie(environnement, debut, fin, touteLaPlateforme, etablissements, motif,
                    motifEnAnglais, urgente, exclueDuCalcul);
        }
    }

    @GetMapping
    public PlanifierLesTravaux.VueDesTravaux lister(HttpServletRequest requete) {
        return travaux.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VueFenetreDeTravaux planifier(HttpServletRequest requete, @Valid @RequestBody DemandeDeFenetre demande) {
        return travaux.planifier(fournisseurContexte.depuis(requete), demande.versSaisie());
    }

    @PostMapping("/{fenetre}/annulation")
    public VueFenetreDeTravaux annuler(HttpServletRequest requete, @PathVariable UUID fenetre) {
        return travaux.annuler(fournisseurContexte.depuis(requete), fenetre);
    }

    @GetMapping("/exclusions")
    public ExclusionsDuMois exclusions(HttpServletRequest requete,
                                       @RequestParam EnvironnementDesTravaux environnement,
                                       @RequestParam YearMonth mois) {
        return exclusions.consulter(fournisseurContexte.depuis(requete), environnement, mois);
    }
}
