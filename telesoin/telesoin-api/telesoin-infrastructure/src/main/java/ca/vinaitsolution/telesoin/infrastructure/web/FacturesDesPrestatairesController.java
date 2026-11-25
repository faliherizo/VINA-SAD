package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.facturation.RapprocherLesFactures;
import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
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

/** Tarifs des ententes et factures des prestataires, rapprochées (critère 9.1, ADR-0067). */
@RestController
@RequestMapping("/api/facturation")
public class FacturesDesPrestatairesController {

    private final RapprocherLesFactures rapprocher;
    private final FournisseurContexte fournisseurContexte;

    public FacturesDesPrestatairesController(RapprocherLesFactures rapprocher, FournisseurContexte fournisseurContexte) {
        this.rapprocher = rapprocher;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Une décision : l'issue, et le motif qu'elle exige. */
    public record DemandeDecision(@NotNull FactureDePrestataire.Issue issue, @Size(max = 500) String motif) {
    }

    @GetMapping("/partenaires/{partenaire}/tarifs")
    public List<RapprocherLesFactures.VueTarif> tarifs(HttpServletRequest requete, @PathVariable UUID partenaire) {
        return rapprocher.tarifs(fournisseurContexte.depuis(requete), partenaire);
    }

    @PostMapping("/partenaires/{partenaire}/tarifs")
    @ResponseStatus(HttpStatus.CREATED)
    public RapprocherLesFactures.VueTarif ajouterUnTarif(HttpServletRequest requete, @PathVariable UUID partenaire,
                                                         @RequestBody RapprocherLesFactures.CommandeTarif commande) {
        return rapprocher.ajouterUnTarif(fournisseurContexte.depuis(requete), partenaire, commande);
    }

    /** Le format qui lira les factures de ce prestataire (ADR-0110). */
    @GetMapping("/partenaires/{partenaire}/format")
    public RapprocherLesFactures.VueFormatEnVigueur format(HttpServletRequest requete, @PathVariable UUID partenaire) {
        return rapprocher.formatEnVigueur(fournisseurContexte.depuis(requete), partenaire);
    }

    @GetMapping("/factures")
    public List<RapprocherLesFactures.VueFacture> factures(HttpServletRequest requete,
                                                           @RequestParam(required = false) UUID partenaire) {
        return rapprocher.factures(fournisseurContexte.depuis(requete), partenaire);
    }

    @PostMapping("/factures")
    @ResponseStatus(HttpStatus.CREATED)
    public RapprocherLesFactures.VueFacture importer(HttpServletRequest requete,
                                                     @RequestBody RapprocherLesFactures.Reception reception) {
        return rapprocher.importer(fournisseurContexte.depuis(requete), reception);
    }

    @GetMapping("/factures/{facture}")
    public RapprocherLesFactures.VueFacture facture(HttpServletRequest requete, @PathVariable UUID facture) {
        return rapprocher.facture(fournisseurContexte.depuis(requete), facture);
    }

    @PostMapping("/factures/{facture}/decision")
    public RapprocherLesFactures.VueFacture decider(HttpServletRequest requete, @PathVariable UUID facture,
                                                    @Valid @RequestBody DemandeDecision demande) {
        return rapprocher.decider(fournisseurContexte.depuis(requete), facture, demande.issue(), demande.motif());
    }
}
