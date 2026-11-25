package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.suivi.ConfierLesSuivis;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Transférer l'épisode de suivi d'un usager à une autre équipe (FONC-P10, ADR-0119). */
@RestController
@RequestMapping("/api/suivis")
public class TransfertDesSuivisController {

    private final ConfierLesSuivis confier;
    private final FournisseurContexte fournisseurContexte;

    public TransfertDesSuivisController(ConfierLesSuivis confier, FournisseurContexte fournisseurContexte) {
        this.confier = confier;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** L'équipe qui reçoit le suivi, et pourquoi. */
    public record DemandeDeTransfert(@NotNull UUID equipe, @NotBlank String motif) {
    }

    @PostMapping("/{identifiantUsager}/equipe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transferer(HttpServletRequest requete, @PathVariable UUID identifiantUsager,
                           @Valid @RequestBody DemandeDeTransfert demande) {
        confier.transferer(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiantUsager),
                new IdentifiantEquipe(demande.equipe()), demande.motif());
    }
}
