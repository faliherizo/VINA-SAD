package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.AssignationRefusee;
import ca.vinaitsolution.telesoin.application.planification.ProposerLaContinuite;
import ca.vinaitsolution.telesoin.application.planification.RemplacerUnIntervenant;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices;
import ca.vinaitsolution.telesoin.application.planification.TransfererLaCharge;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Continuité des suivis (critères 2.7, 5.5, 5.11 et 5.12 du Devis, ADR-0044) : remplacer un intervenant
 * sur une intervention planifiée, suspendre et reprendre les services d'un usager, transférer une charge
 * — le suivi d'un usager ou toute la charge d'un intervenant —, après en avoir vu l'aperçu.
 *
 * <p>Comme l'assignation (ADR-0040), un remplacement ou un transfert en conflit répond <strong>409</strong>
 * si ses conflits ne sont que des avertissements — la même requête, avec un motif, les accepte — et
 * <strong>422</strong> si l'un d'eux la bloque.
 *
 * <p>Pour les absences d'un intervenant, la continuité propose la voie que fixe le seuil du type d'absence — transfert
 * temporaire ou réaffectation à l'occurrence (US-584, ADR-0186) —; un transfert temporaire se rend ensuite.
 */
@RestController
@RequestMapping("/api/planification")
public class ContinuiteController {

    private final RemplacerUnIntervenant remplacer;
    private final SuspendreLesServices suspendre;
    private final TransfererLaCharge transferer;
    private final ProposerLaContinuite proposer;
    private final FournisseurContexte fournisseurContexte;

    public ContinuiteController(RemplacerUnIntervenant remplacer, SuspendreLesServices suspendre,
                                TransfererLaCharge transferer, ProposerLaContinuite proposer,
                                FournisseurContexte fournisseurContexte) {
        this.remplacer = remplacer;
        this.suspendre = suspendre;
        this.transferer = transferer;
        this.proposer = proposer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Les absences en cours ou à venir d'un intervenant, chacune avec la voie que propose le seuil de son type. */
    @GetMapping("/intervenants/{intervenant}/propositions-de-continuite")
    public List<VuesDeLaContinuite.VuePropositionDeContinuite> propositions(HttpServletRequest requete,
                                                                            @PathVariable String intervenant) {
        return proposer.propositions(contexte(requete), intervenant);
    }

    /** Les interventions à venir d'un intervenant, celles où il est indisponible signalées. */
    @GetMapping("/intervenants/{intervenant}/occurrences-a-remplacer")
    public List<VuesDeLaContinuite.VueOccurrenceARemplacer> aRemplacer(
            HttpServletRequest requete, @PathVariable String intervenant,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        return remplacer.occurrencesARemplacer(contexte(requete), intervenant, du, au);
    }

    @GetMapping("/occurrences/{occurrence}/remplacants")
    public List<VuesDeLaContinuite.VueRemplacant> remplacants(HttpServletRequest requete,
                                                              @PathVariable String occurrence,
                                                              @RequestParam String sortant) {
        return remplacer.remplacants(contexte(requete), occurrence, sortant);
    }

    @PostMapping("/occurrences/{occurrence}/remplacement")
    public VuesDeLaPlanification.VueAssignation remplacer(HttpServletRequest requete, @PathVariable String occurrence,
                                                          @RequestBody RemplacerUnIntervenant.CommandeRemplacement
                                                                  commande) {
        return remplacer.remplacer(contexte(requete), occurrence, commande);
    }

    @PostMapping("/usagers/{usager}/suspensions")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDeLaContinuite.VueSuspension suspendre(HttpServletRequest requete, @PathVariable UUID usager,
                                                      @RequestBody SuspendreLesServices.CommandeSuspension commande) {
        return suspendre.suspendre(contexte(requete), usager, commande);
    }

    @GetMapping("/usagers/{usager}/suspensions")
    public List<VuesDeLaContinuite.VueSuspension> suspensions(HttpServletRequest requete,
                                                              @PathVariable UUID usager) {
        return suspendre.suspensionsDe(contexte(requete), usager);
    }

    @PostMapping("/suspensions/{suspension}/reprise")
    public VuesDeLaContinuite.VueSuspension reprendre(HttpServletRequest requete, @PathVariable String suspension,
                                                      @RequestBody SuspendreLesServices.CommandeReprise commande) {
        return suspendre.reprendre(contexte(requete), suspension, commande);
    }

    /** L'aperçu d'un transfert : rien n'est écrit. */
    @PostMapping("/transferts/apercu")
    public VuesDeLaContinuite.VueApercu apercu(HttpServletRequest requete,
                                               @RequestBody TransfererLaCharge.CommandeTransfert commande) {
        return transferer.apercu(contexte(requete), commande);
    }

    @PostMapping("/transferts")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDeLaContinuite.VueTransfert transferer(HttpServletRequest requete,
                                                      @RequestBody TransfererLaCharge.CommandeTransfert commande) {
        return transferer.transferer(contexte(requete), commande);
    }

    /** Rend un transfert temporaire à l'intervenant de retour : ce qu'il avait fait passer et qui reste à rendre. */
    @PostMapping("/transferts/{transfert}/retour")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDeLaContinuite.VueTransfert rendre(HttpServletRequest requete, @PathVariable String transfert,
                                                  @RequestBody TransfererLaCharge.CommandeRetour commande) {
        return transferer.rendre(contexte(requete), transfert, commande);
    }

    @GetMapping("/transferts")
    public List<VuesDeLaContinuite.VueTransfert> transferts(HttpServletRequest requete,
                                                            @RequestParam(required = false) UUID usager) {
        return transferer.transferts(contexte(requete), usager);
    }

    /** 409 : des avertissements attendent un motif; 422 : un conflit bloque. Les conflits suivent, en clair. */
    @ExceptionHandler(AssignationRefusee.class)
    public ResponseEntity<ProblemDetail> enConflit(AssignationRefusee refus) {
        HttpStatus statut = refus.estBloquee() ? HttpStatus.UNPROCESSABLE_ENTITY : HttpStatus.CONFLICT;
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(statut, refus.getMessage());
        probleme.setTitle(refus.estBloquee() ? "Remplacement bloqué" : "Avertissements à accepter");
        probleme.setProperty("conflits", refus.conflits());
        return ResponseEntity.status(statut).body(probleme);
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
