package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Clé maîtresse d'un établissement, côté exploitation (Devis 16.10, ADR-0060) : le registre de son cycle de vie, et
 * sa rotation. Sous {@code /api/exploitation} : réservé au super-administrateur par la chaîne de sécurité.
 */
@RestController
@RequestMapping("/api/exploitation/etablissements/{code}/cles")
public class ClesDesEtablissementsController {

    private final GererLesCles cles;
    private final FournisseurContexte fournisseurContexte;

    public ClesDesEtablissementsController(GererLesCles cles, FournisseurContexte fournisseurContexte) {
        this.cles = cles;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeRotation(@NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping
    public List<GererLesCles.VueEvenement> registre(HttpServletRequest requete, @PathVariable String code) {
        return cles.registre(fournisseurContexte.depuis(requete), new IdentifiantEtablissement(code));
    }

    @PostMapping("/rotation")
    public GererLesCles.VueEvenement pivoter(HttpServletRequest requete, @PathVariable String code,
                                            @Valid @RequestBody DemandeRotation demande) {
        return cles.pivoter(fournisseurContexte.depuis(requete), new IdentifiantEtablissement(code), demande.motif());
    }
}
