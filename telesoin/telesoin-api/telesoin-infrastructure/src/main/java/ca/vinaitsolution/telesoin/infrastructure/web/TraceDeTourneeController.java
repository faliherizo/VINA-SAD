package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.tournee.RecueillirLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.route.TraceExecutee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tracé de la route exécutée (critère 6.6 du Devis, ADR-0207) : l'application mobile y envoie, au retour du réseau, les
 * positions relevées pendant la tournée de la personne connectée. Le recueil est un réglage de l'établissement, éteint
 * par défaut : éteint, l'envoi est refusé (422) et rien n'est gardé.
 */
@RestController
@RequestMapping("/api/terrain/positions")
public class TraceDeTourneeController {

    private final RecueillirLaTraceExecutee recueillir;
    private final FournisseurContexte fournisseurContexte;

    public TraceDeTourneeController(RecueillirLaTraceExecutee recueillir, FournisseurContexte fournisseurContexte) {
        this.recueillir = recueillir;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Une position relevée par l'appareil; son incertitude, en mètres, décide si elle est gardée. */
    public record PositionDeLaTournee(@NotNull Instant releveeA, @NotNull Double latitude, @NotNull Double longitude,
                                      @NotNull Double precisionMetres) {

        TraceExecutee.Releve releve() {
            return new TraceExecutee.Releve(releveeA, latitude, longitude, precisionMetres);
        }
    }

    /** Les positions en attente sur l'appareil. */
    public record LotDePositions(@NotNull @Size(min = 1, max = RecueillirLaTraceExecutee.POSITIONS_PAR_LOT_MAXIMUM)
                                 List<@NotNull @Valid PositionDeLaTournee> positions) {
    }

    @PostMapping
    public RecueillirLaTraceExecutee.VueRecueil recueillir(HttpServletRequest requete,
                                                           @Valid @RequestBody LotDePositions lot) {
        return recueillir.recueillir(fournisseurContexte.depuis(requete),
                lot.positions().stream().map(PositionDeLaTournee::releve).toList());
    }
}
