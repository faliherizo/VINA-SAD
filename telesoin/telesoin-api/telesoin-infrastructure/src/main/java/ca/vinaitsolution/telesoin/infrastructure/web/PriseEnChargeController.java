package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.suivi.ConsulterLaPriseEnCharge;
import ca.vinaitsolution.telesoin.application.suivi.OuvrirUnePriseEnCharge;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * La prise en charge d'un usager par une équipe (ADR-0166) : ce qui fonde la portée d'équipe de son dossier, avec ou
 * sans télésurveillance.
 */
@RestController
@RequestMapping("/api/suivis/{identifiantUsager}/prise-en-charge")
public class PriseEnChargeController {

    private final ConsulterLaPriseEnCharge consulter;
    private final OuvrirUnePriseEnCharge ouvrir;
    private final FournisseurContexte fournisseurContexte;

    public PriseEnChargeController(ConsulterLaPriseEnCharge consulter, OuvrirUnePriseEnCharge ouvrir,
                                   FournisseurContexte fournisseurContexte) {
        this.consulter = consulter;
        this.ouvrir = ouvrir;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** L'équipe responsable de la prise en charge à ouvrir. */
    public record DemandePriseEnCharge(@NotNull UUID equipe) {
    }

    /** Une prise en charge ouverte : l'identifiant de son épisode. */
    public record PriseEnChargeOuverte(UUID episode) {
    }

    /** La prise en charge en cours, ou 204 si aucune équipe ne prend l'usager en charge. */
    @GetMapping
    public ResponseEntity<ConsulterLaPriseEnCharge.VuePriseEnCharge> consulter(HttpServletRequest requete,
                                                                              @PathVariable UUID identifiantUsager) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return consulter.executer(contexte, new IdentifiantUsager(identifiantUsager))
                .map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PriseEnChargeOuverte ouvrir(HttpServletRequest requete, @PathVariable UUID identifiantUsager,
                                       @Valid @RequestBody DemandePriseEnCharge demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return new PriseEnChargeOuverte(ouvrir.executer(contexte, new IdentifiantUsager(identifiantUsager),
                new IdentifiantEquipe(demande.equipe())));
    }
}
