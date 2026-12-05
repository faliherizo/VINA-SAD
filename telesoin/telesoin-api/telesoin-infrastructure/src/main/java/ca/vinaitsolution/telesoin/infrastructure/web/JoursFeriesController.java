package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.GererLesJoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Devis 14.1 et 14.8 (ADR-0192) — les jours fériés du contrat, que l'exploitation inscrit et retire. Sous
 * {@code /api/exploitation} : réservé au super-administrateur par la chaîne de sécurité comme par le cas d'utilisation.
 */
@RestController
@RequestMapping("/api/exploitation/jours-feries")
public class JoursFeriesController {

    private final GererLesJoursFeries jours;
    private final FournisseurContexte fournisseurContexte;

    public JoursFeriesController(GererLesJoursFeries jours, FournisseurContexte fournisseurContexte) {
        this.jours = jours;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** @param libelleEnAnglais facultatif */
    public record DemandeDeJourFerie(
            @NotNull LocalDate jour,
            @NotBlank @Size(max = JourFerie.LIBELLE_AU_PLUS) String libelle,
            @Size(max = JourFerie.LIBELLE_AU_PLUS) String libelleEnAnglais) {

        GererLesJoursFeries.Saisie versSaisie() {
            return new GererLesJoursFeries.Saisie(jour, libelle, libelleEnAnglais);
        }
    }

    @GetMapping
    public GererLesJoursFeries.VueDesJoursFeries lister(HttpServletRequest requete) {
        return jours.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesJoursFeries.VueJourFerie inscrire(HttpServletRequest requete,
                                                     @Valid @RequestBody DemandeDeJourFerie demande) {
        return jours.inscrire(fournisseurContexte.depuis(requete), demande.versSaisie());
    }

    @DeleteMapping("/{jour}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(HttpServletRequest requete,
                        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate jour) {
        jours.retirer(fournisseurContexte.depuis(requete), jour);
    }
}
