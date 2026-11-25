package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.billetterie.ConsulterLeRapportDuSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.TraiterLesDemandesDeSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.VueDuBillet;
import ca.vinaitsolution.telesoin.application.billetterie.VueDuRapportDuSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.EvenementDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Billetterie du soutien de la plateforme (Devis 14.2, 13.8; Contrat 10.19; ADR-0105) : la file des demandes de tous
 * les établissements et de la supervision, leur traitement, et le rapport mensuel des délais. Réservée à
 * l'exploitation (super-administration), comme toute adresse {@code /api/exploitation/**}.
 */
@RestController
public class BilletterieDuSoutienController {

    private final TraiterLesDemandesDeSoutien traiter;
    private final ConsulterLeRapportDuSoutien rapport;
    private final FournisseurContexte contexte;

    public BilletterieDuSoutienController(TraiterLesDemandesDeSoutien traiter, ConsulterLeRapportDuSoutien rapport,
                                          FournisseurContexte contexte) {
        this.traiter = traiter;
        this.rapport = rapport;
        this.contexte = contexte;
    }

    public record Qualification(@NotNull PrioriteDeSoutien priorite) {
    }

    public record Commentaire(@NotBlank @Size(max = EvenementDuBillet.LONGUEUR_DU_TEXTE) String texte,
                              boolean interne) {
    }

    public record Solution(@NotBlank @Size(max = EvenementDuBillet.LONGUEUR_DU_TEXTE) String texte) {
    }

    @GetMapping("/api/exploitation/billetterie")
    @Operation(summary = "File du soutien", description = "Les demandes non fermées de tous les établissements et de "
            + "la supervision, avec leurs échéances de prise en charge et de résolution. Réservé à l'exploitation.")
    public List<VueDuBillet> file(HttpServletRequest requete) {
        return traiter.file(contexte.depuis(requete));
    }

    @GetMapping("/api/exploitation/billetterie/rapport")
    @Operation(summary = "Rapport d'exploitation : délais du soutien d'un mois",
            description = "Demandes ouvertes pendant le mois (AAAA-MM, calendrier du Québec; le mois en cours s'il est "
                    + "omis) : nombre par priorité, respect des cibles et délais réels de prise en charge et de "
                    + "résolution, cibles en clair (« non fixé » sinon). 400 si le mois est malformé.")
    public VueDuRapportDuSoutien rapport(HttpServletRequest requete,
                                         @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM")
                                         YearMonth mois) {
        return rapport.duMois(contexte.depuis(requete), mois);
    }

    @GetMapping("/api/exploitation/billetterie/{demande}")
    @Operation(summary = "Une demande de soutien, notes internes comprises", description = "404 si elle n'existe pas.")
    public VueDuBillet consulter(HttpServletRequest requete, @PathVariable UUID demande) {
        return traiter.consulter(contexte.depuis(requete), demande);
    }

    @PostMapping("/api/exploitation/billetterie/{demande}/qualification")
    @Operation(summary = "Attribuer la priorité (Contrat 10.19.01)",
            description = "422 si la demande est résolue ou fermée.")
    public VueDuBillet qualifier(HttpServletRequest requete, @PathVariable UUID demande,
                                 @Valid @RequestBody Qualification qualification) {
        return traiter.qualifier(contexte.depuis(requete), demande, qualification.priorite());
    }

    @PostMapping("/api/exploitation/billetterie/{demande}/prise-en-charge")
    @Operation(summary = "Prendre en charge (retour d'appel, Contrat 10.19.04)",
            description = "Arrête le délai de réponse. 422 si la demande n'est pas ouverte.")
    public VueDuBillet prendreEnCharge(HttpServletRequest requete, @PathVariable UUID demande) {
        return traiter.prendreEnCharge(contexte.depuis(requete), demande);
    }

    @PostMapping("/api/exploitation/billetterie/{demande}/commentaires")
    @Operation(summary = "Commenter, publiquement ou en note interne",
            description = "Une note interne n'est jamais rendue au demandeur. 422 si la demande est fermée.")
    public VueDuBillet commenter(HttpServletRequest requete, @PathVariable UUID demande,
                                 @Valid @RequestBody Commentaire commentaire) {
        return traiter.commenter(contexte.depuis(requete), demande,
                new TraiterLesDemandesDeSoutien.Commentaire(commentaire.texte(), commentaire.interne()));
    }

    @PostMapping("/api/exploitation/billetterie/{demande}/resolution")
    @Operation(summary = "Résoudre (Contrat 10.19.05)",
            description = "La correction ou le contournement appliqué; arrête le délai de résolution. 422 si la "
                    + "demande n'est pas prise en charge.")
    public VueDuBillet resoudre(HttpServletRequest requete, @PathVariable UUID demande,
                                @Valid @RequestBody Solution solution) {
        return traiter.resoudre(contexte.depuis(requete), demande, solution.texte());
    }

    @PostMapping("/api/exploitation/billetterie/{demande}/fermeture")
    @Operation(summary = "Fermer une demande résolue", description = "422 si la demande n'est pas résolue.")
    public VueDuBillet fermer(HttpServletRequest requete, @PathVariable UUID demande) {
        return traiter.fermer(contexte.depuis(requete), demande);
    }
}
