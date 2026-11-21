package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.RapprocherLesServices;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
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
 * Services rendus, corrections et rapprochement (critères 7.1 à 7.6, 2.3 et 9.1 du Devis, ADR-0043). Les
 * droits et la portée d'équipe se décident dans les cas d'utilisation; les saisies se valident dans le
 * domaine, qui dit quoi corriger (422). Les heures sont locales à l'établissement.
 */
@RestController
@RequestMapping("/api/services-rendus")
public class ServicesRendusController {

    private final ConfirmerLesServicesRendus confirmer;
    private final CorrigerLesServicesRendus corriger;
    private final RapprocherLesServices rapprocher;
    private final FournisseurContexte fournisseurContexte;

    public ServicesRendusController(ConfirmerLesServicesRendus confirmer, CorrigerLesServicesRendus corriger,
                                    RapprocherLesServices rapprocher, FournisseurContexte fournisseurContexte) {
        this.confirmer = confirmer;
        this.corriger = corriger;
        this.rapprocher = rapprocher;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** L'occurrence prévue, son service rendu et ses versions, ses écarts, et ce qu'on peut y faire. */
    @GetMapping("/occurrences/{occurrence}")
    public VuesDesServicesRendus.VueOccurrence occurrence(HttpServletRequest requete, @PathVariable String occurrence) {
        return confirmer.consulter(contexte(requete), occurrence);
    }

    /** Les occurrences que couvrent les mandats du partenaire de la personne (critère 8.5, ADR-0047). */
    @GetMapping("/partenaire/occurrences")
    public List<VuesDesServicesRendus.VueOccurrenceDuMandat> occurrencesDuPartenaire(HttpServletRequest requete) {
        return confirmer.occurrencesDuPartenaire(contexte(requete));
    }

    @PostMapping("/occurrences/{occurrence}")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDesServicesRendus.VueOccurrence confirmer(HttpServletRequest requete, @PathVariable String occurrence,
                                                         @RequestBody CommandeConstat commande) {
        return confirmer.confirmer(contexte(requete), occurrence, commande);
    }

    @PostMapping("/{service}/corrections")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDesServicesRendus.VueOccurrence proposer(HttpServletRequest requete, @PathVariable String service,
                                                        @RequestBody CorrigerLesServicesRendus.CommandeCorrection
                                                                commande) {
        return corriger.proposer(contexte(requete), service, commande);
    }

    @PostMapping("/{service}/corrections/{numero}/decision")
    public VuesDesServicesRendus.VueOccurrence decider(HttpServletRequest requete, @PathVariable String service,
                                                       @PathVariable int numero,
                                                       @RequestBody CorrigerLesServicesRendus.CommandeDecision commande) {
        return corriger.decider(contexte(requete), service, numero, commande);
    }

    @GetMapping("/corrections")
    public List<VuesDesServicesRendus.VueCorrection> corrections(HttpServletRequest requete) {
        return corriger.aApprouver(contexte(requete));
    }

    @GetMapping("/ecarts")
    public VuesDesServicesRendus.VueEcarts ecarts(HttpServletRequest requete,
                                                  @RequestParam(required = false)
                                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                                  @RequestParam(required = false)
                                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                                                  @RequestParam(required = false) UUID equipe) {
        return rapprocher.ecarts(contexte(requete), du, au, equipe);
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
