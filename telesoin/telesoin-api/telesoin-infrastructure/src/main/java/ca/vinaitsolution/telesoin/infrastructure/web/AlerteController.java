package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.alerte.TraiterAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.Disposition;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Traitement d'une alerte par un intervenant. Chaque action est horodatée et attribuée. */
@RestController
@RequestMapping("/api/alertes")
@PreAuthorize("hasAuthority('ROLE_TS_INTERVENANT')")
public class AlerteController {

    private final TraiterAlerte traiterAlerte;
    private final FournisseurContexte fournisseurContexte;

    public AlerteController(TraiterAlerte traiterAlerte, FournisseurContexte fournisseurContexte) {
        this.traiterAlerte = traiterAlerte;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeFermeture(
            @NotNull(message = "La fermeture d'une alerte exige une disposition documentée.")
            Disposition disposition,

            @jakarta.validation.constraints.Size(max = 1024,
                    message = "La note ne peut pas dépasser 1024 caractères.")
            String note) {
    }

    public record DemandeEscalade(
            @jakarta.validation.constraints.Size(max = 1024,
                    message = "La justification ne peut pas dépasser 1024 caractères.")
            String justification) {
    }

    @PostMapping("/{identifiant}/consultation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void consulter(HttpServletRequest requete, @PathVariable UUID identifiant) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        traiterAlerte.consulter(contexte, identifiant);
    }

    @PostMapping("/{identifiant}/prise-en-charge")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void prendreEnCharge(HttpServletRequest requete, @PathVariable UUID identifiant) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        traiterAlerte.prendreEnCharge(contexte, identifiant);
    }

    @PostMapping("/{identifiant}/escalade")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void escalader(HttpServletRequest requete, @PathVariable UUID identifiant,
                          @Valid @RequestBody DemandeEscalade demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        traiterAlerte.escalader(contexte, identifiant, demande.justification());
    }

    @PostMapping("/{identifiant}/fermeture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void fermer(HttpServletRequest requete, @PathVariable UUID identifiant,
                       @Valid @RequestBody DemandeFermeture demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        traiterAlerte.fermer(contexte, identifiant, demande.disposition(), demande.note());
    }
}
