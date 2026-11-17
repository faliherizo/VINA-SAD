package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.parc.GererLeParc;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

/**
 * Parc d'appareils : inventaire, attribution et cycle logistique (sections 9, 11 et 12 de l'avis).
 *
 * <p>La plateforme pilote la logistique sans effectuer les déplacements : elle dit ce qui est chez
 * qui, depuis quand, et ce qui doit être récupéré. C'est exactement la répartition annoncée au
 * document 3 de la réponse, où le terrain relève d'un partenaire ou des ressources de proximité.
 */
@RestController
@RequestMapping("/api/parc")
public class ParcController {

    private final GererLeParc gererLeParc;
    private final FournisseurContexte fournisseurContexte;

    public ParcController(GererLeParc gererLeParc, FournisseurContexte fournisseurContexte) {
        this.gererLeParc = gererLeParc;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeEntree(@NotBlank String numeroDeSerie, @NotNull FamilleAppareil famille,
                                String modele) {
    }

    public record DemandeAttribution(@NotNull UUID usager) {
    }

    public record DemandeMotif(@NotBlank String motif) {
    }

    @GetMapping
    public Page<GererLeParc.LigneParc> inventaire(
            HttpServletRequest requete,
            @RequestParam(required = false) EtatAppareil etat,
            @RequestParam(required = false) FamilleAppareil famille,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {

        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return gererLeParc.inventaire(contexte, etat, famille, Pagination.de(page, taille));
    }

    @GetMapping("/compteurs")
    public DepotParc.CompteursParc compteurs(HttpServletRequest requete) {
        return gererLeParc.compteurs(fournisseurContexte.depuis(requete));
    }

    @GetMapping("/usagers/{identifiantUsager}")
    public List<GererLeParc.LigneParc> chezLUsager(HttpServletRequest requete,
                                                    @PathVariable UUID identifiantUsager) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return gererLeParc.chezLUsager(contexte, new IdentifiantUsager(identifiantUsager));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse entrerEnParc(HttpServletRequest requete,
                                                      @Valid @RequestBody DemandeEntree demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        gererLeParc.entrerEnParc(contexte, new GererLeParc.CommandeEntree(
                demande.numeroDeSerie(), demande.famille(), demande.modele()));
        return new EspaceUsagerController.Accuse(demande.numeroDeSerie(), "Appareil entré en parc.");
    }

    @PostMapping("/{numeroDeSerie}/attribution")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void attribuer(HttpServletRequest requete, @PathVariable String numeroDeSerie,
                          @Valid @RequestBody DemandeAttribution demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        gererLeParc.attribuer(contexte, numeroDeSerie, new IdentifiantUsager(demande.usager()));
    }

    @PostMapping("/{numeroDeSerie}/activation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activer(HttpServletRequest requete, @PathVariable String numeroDeSerie) {
        gererLeParc.activer(fournisseurContexte.depuis(requete), numeroDeSerie);
    }

    @PostMapping("/{numeroDeSerie}/defaut")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void signalerUnDefaut(HttpServletRequest requete, @PathVariable String numeroDeSerie,
                                 @Valid @RequestBody DemandeMotif demande) {
        gererLeParc.signalerUnDefaut(fournisseurContexte.depuis(requete), numeroDeSerie,
                demande.motif());
    }

    @PostMapping("/{numeroDeSerie}/recuperation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recuperer(HttpServletRequest requete, @PathVariable String numeroDeSerie,
                          @Valid @RequestBody DemandeMotif demande) {
        gererLeParc.demanderLaRecuperation(fournisseurContexte.depuis(requete), numeroDeSerie,
                demande.motif());
    }

    @PostMapping("/{numeroDeSerie}/desinfection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desinfecter(HttpServletRequest requete, @PathVariable String numeroDeSerie) {
        gererLeParc.mettreEnDesinfection(fournisseurContexte.depuis(requete), numeroDeSerie);
    }

    @PostMapping("/{numeroDeSerie}/remise-en-stock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remettreEnStock(HttpServletRequest requete, @PathVariable String numeroDeSerie) {
        gererLeParc.remettreEnStock(fournisseurContexte.depuis(requete), numeroDeSerie);
    }
}
