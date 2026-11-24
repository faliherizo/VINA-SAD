package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.tournee.ReconcilierLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaReconciliation.VueReconciliation;
import ca.vinaitsolution.telesoin.domain.tournee.EtatChangeDepuisLaLecture;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Réconciliation des saisies de terrain en conflit (critère 6.9 du Devis, ADR-0084), ouverte depuis la tâche
 * {@code SYNCHRONISATION}. Les droits se décident dans le cas d'utilisation; une règle métier non respectée donne
 * 422, un service qui a changé depuis la lecture un conflit (409).
 */
@RestController
@RequestMapping("/api/terrain/reconciliations")
public class ReconciliationsController {

    private final ReconcilierLesSaisies reconcilier;
    private final FournisseurContexte fournisseurContexte;

    public ReconciliationsController(ReconcilierLesSaisies reconcilier, FournisseurContexte fournisseurContexte) {
        this.reconcilier = reconcilier;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** La version du service que l'écran montrait. */
    public record DemandeApplication(@Min(0) Integer versionLue) {
    }

    /** Pourquoi la saisie est écartée. */
    public record DemandeEcart(@Size(max = 1000) String motif) {
    }

    @GetMapping("/{tache}")
    public VueReconciliation consulter(HttpServletRequest requete, @PathVariable String tache) {
        return reconcilier.consulter(fournisseurContexte.depuis(requete), tache);
    }

    @PostMapping("/{tache}/application")
    public VueReconciliation appliquer(HttpServletRequest requete, @PathVariable String tache,
                                       @Valid @RequestBody DemandeApplication demande) {
        return reconcilier.appliquer(fournisseurContexte.depuis(requete), tache, demande.versionLue());
    }

    @PostMapping("/{tache}/ecart")
    public VueReconciliation ecarter(HttpServletRequest requete, @PathVariable String tache,
                                     @Valid @RequestBody DemandeEcart demande) {
        return reconcilier.ecarter(fournisseurContexte.depuis(requete), tache, demande.motif());
    }

    @ExceptionHandler(EtatChangeDepuisLaLecture.class)
    public ProblemDetail etatChange(EtatChangeDepuisLaLecture conflit) {
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, conflit.getMessage());
        probleme.setTitle("Service changé depuis votre lecture");
        return probleme;
    }
}
