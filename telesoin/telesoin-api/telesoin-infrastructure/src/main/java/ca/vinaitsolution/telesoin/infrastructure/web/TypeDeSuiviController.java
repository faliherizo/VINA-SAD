package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.suivi.DeclarerLeTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DemandeDeTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * US-630 — le type de suivi, court ou long terme, de l'épisode ouvert d'un usager : la fin prévue le déduit, une
 * intervenante peut l'imposer avec un motif. C'est ce que la facturation des usagers lit (ADR-0250).
 */
@RestController
@RequestMapping("/api/suivis/{identifiantUsager}/type-de-suivi")
public class TypeDeSuiviController {

    private final DeclarerLeTypeDeSuivi declarer;
    private final FournisseurContexte contexte;

    public TypeDeSuiviController(DeclarerLeTypeDeSuivi declarer, FournisseurContexte contexte) {
        this.declarer = declarer;
        this.contexte = contexte;
    }

    /** Une fin prévue, un type imposé, ou les deux; un motif dès que le type change ou contredit la fin prévue. */
    public record DemandeDeType(LocalDate finPrevue, TypeDeSuivi type,
                                @Size(max = 500, message = "Le motif tient en 500 caractères au plus.")
                                String motif) {
    }

    @GetMapping
    public DeclarerLeTypeDeSuivi.VueDuTypeDeSuivi consulter(HttpServletRequest requete,
                                                            @PathVariable UUID identifiantUsager) {
        return declarer.consulter(contexte.depuis(requete), new IdentifiantUsager(identifiantUsager));
    }

    @PutMapping
    public DeclarerLeTypeDeSuivi.VueDuTypeDeSuivi declarer(HttpServletRequest requete,
                                                           @PathVariable UUID identifiantUsager,
                                                           @Valid @RequestBody DemandeDeType demande) {
        return declarer.declarer(contexte.depuis(requete), new IdentifiantUsager(identifiantUsager),
                new DemandeDeTypeDeSuivi(demande.finPrevue(), demande.type(), demande.motif()));
    }
}
