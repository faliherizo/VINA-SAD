package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.tournee.CommandeDeSaisie;
import ca.vinaitsolution.telesoin.application.tournee.IdentifiantClientDejaEmploye;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeConfirmation;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeFormulaire;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeNote;
import ca.vinaitsolution.telesoin.application.tournee.SynchroniserLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.TelechargerLaTournee;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VuePaquet;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueSynchronisation;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Application mobile de l'intervenant : paquet de tournée et synchronisation des saisies faites hors ligne
 * (critères 6.4, 6.8 et 6.9 du Devis, ADR-0050). Les droits se décident dans les cas d'utilisation; une saisie
 * mal formée est refusée ici (400), une règle métier non respectée par le domaine (422), un identifiant client
 * réemployé pour une autre saisie par un conflit (409).
 */
@RestController
@RequestMapping("/api/terrain")
public class TerrainController {

    private final TelechargerLaTournee tournee;
    private final SynchroniserLesSaisies synchronisation;
    private final FournisseurContexte fournisseurContexte;

    public TerrainController(TelechargerLaTournee tournee, SynchroniserLesSaisies synchronisation,
                             FournisseurContexte fournisseurContexte) {
        this.tournee = tournee;
        this.synchronisation = synchronisation;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le lot soumis par l'appareil au retour du réseau. */
    public record Lot(@NotNull List<@NotNull @Valid Saisie> saisies) {
    }

    /** Une saisie; {@code confirmation}, {@code note} ou {@code formulaire} selon sa nature. */
    public record Saisie(@NotNull UUID identifiantClient, @NotNull NatureDOperation nature, @NotNull UUID occurrence,
                         @NotNull @Min(0) Integer versionAttendue, @NotNull Instant saisieA,
                         SaisieDeConfirmation confirmation, SaisieDeNote note, SaisieDeFormulaire formulaire) {

        CommandeDeSaisie commande() {
            return new CommandeDeSaisie(new OperationDeTerrain(identifiantClient, nature, occurrence, versionAttendue,
                    saisieA), confirmation, note, formulaire);
        }
    }

    /**
     * @param langage version du langage d'expressions que l'appareil évalue (ADR-0140); absente d'une application
     *                antérieure, qui n'emporte alors aucun formulaire à évaluer
     */
    @GetMapping("/tournee")
    public VuePaquet tournee(HttpServletRequest requete,
                             @RequestParam(name = "langage", defaultValue = "0") int langage) {
        return tournee.telecharger(fournisseurContexte.depuis(requete), langage);
    }

    @PostMapping("/synchronisations")
    public VueSynchronisation synchroniser(HttpServletRequest requete, @Valid @RequestBody Lot lot) {
        return synchronisation.synchroniser(fournisseurContexte.depuis(requete),
                lot.saisies().stream().map(Saisie::commande).toList());
    }

    @ExceptionHandler(IdentifiantClientDejaEmploye.class)
    public org.springframework.http.ResponseEntity<ProblemDetail> conflit(IdentifiantClientDejaEmploye refus) {
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, refus.getMessage());
        probleme.setTitle("Identifiant client déjà employé");
        return org.springframework.http.ResponseEntity.status(HttpStatus.CONFLICT).body(probleme);
    }
}
