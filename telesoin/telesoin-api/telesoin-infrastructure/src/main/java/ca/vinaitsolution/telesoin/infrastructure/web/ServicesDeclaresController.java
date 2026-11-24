package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.ServicesDeclaresParLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.ServicesDeclaresParLesPartenaires.VueServiceDeclare;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les services rendus hors plan, déclarés par les partenaires (critère 8.5; ADR-0081) : déclarés au portail,
 * reconnus ou contestés par l'équipe qui suit le mandat.
 */
@RestController
public class ServicesDeclaresController {

    private final ServicesDeclaresParLesPartenaires services;
    private final FournisseurContexte fournisseurContexte;

    public ServicesDeclaresController(ServicesDeclaresParLesPartenaires services,
                                      FournisseurContexte fournisseurContexte) {
        this.services = services;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le jour, la durée en minutes et ce qui a été fait. */
    public record DemandeService(LocalDate rendu, Integer dureeEnMinutes, @Size(max = 2000) String description) {
    }

    /** Reconnu, ou contesté avec un motif. */
    public record DemandeDecision(Boolean reconnu, @Size(max = 2000) String motif) {
    }

    @GetMapping("/api/portail-partenaire/services-declares")
    public List<VueServiceDeclare> mesServices(HttpServletRequest requete) {
        return services.mesServices(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/api/portail-partenaire/mandats/{mandat}/services-declares")
    @ResponseStatus(HttpStatus.CREATED)
    public List<VueServiceDeclare> declarer(HttpServletRequest requete, @PathVariable String mandat,
                                            @Valid @RequestBody DemandeService demande) {
        return services.declarer(fournisseurContexte.depuis(requete), mandat,
                new ServicesDeclaresParLesPartenaires.CommandeService(demande.rendu(), demande.dureeEnMinutes(),
                        demande.description()));
    }

    @GetMapping("/api/mandats-partenaires/{mandat}/services-declares")
    public List<VueServiceDeclare> duMandat(HttpServletRequest requete, @PathVariable String mandat) {
        return services.duMandat(fournisseurContexte.depuis(requete), mandat);
    }

    @PostMapping("/api/mandats-partenaires/{mandat}/services-declares/{service}/decision")
    public List<VueServiceDeclare> decider(HttpServletRequest requete, @PathVariable String mandat,
                                           @PathVariable String service, @Valid @RequestBody DemandeDecision demande) {
        return services.decider(fournisseurContexte.depuis(requete), mandat, service,
                new ServicesDeclaresParLesPartenaires.CommandeDecision(demande.reconnu(), demande.motif()));
    }
}
