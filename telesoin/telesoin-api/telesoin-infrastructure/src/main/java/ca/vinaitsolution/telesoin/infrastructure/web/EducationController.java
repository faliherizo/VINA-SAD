package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.education.GererLeContenuEducatif;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
 * Bibliothèque de contenu éducatif et remises aux usagers (section 8 et 10.4 de l'avis).
 *
 * <p>Aucune remise ne quitte la plateforme : la fiche apparaît dans l'espace de l'usager, jamais dans
 * un courriel. Même position qu'en messagerie (AD-20), et pour la même raison.
 */
@RestController
@RequestMapping("/api/education")
public class EducationController {

    private final GererLeContenuEducatif gererLeContenuEducatif;
    private final FournisseurContexte fournisseurContexte;

    public EducationController(GererLeContenuEducatif gererLeContenuEducatif,
                               FournisseurContexte fournisseurContexte) {
        this.gererLeContenuEducatif = gererLeContenuEducatif;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandePublication(@NotBlank String code, @NotBlank String titre, String resume,
                                     @NotBlank String contenu, String langue) {
    }

    public record DemandeRemise(@NotBlank String codeFiche) {
    }

    @GetMapping("/fiches")
    public Page<GererLeContenuEducatif.VueFiche> bibliotheque(
            HttpServletRequest requete,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {
        return gererLeContenuEducatif.bibliotheque(contexte(requete), Pagination.de(page, taille));
    }

    @PostMapping("/fiches")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse publier(HttpServletRequest requete,
                                                 @Valid @RequestBody DemandePublication demande) {
        int numero = gererLeContenuEducatif.publier(contexte(requete),
                new GererLeContenuEducatif.CommandePublication(demande.code(), demande.titre(),
                        demande.resume(), demande.contenu(), demande.langue()));
        return new EspaceUsagerController.Accuse(String.valueOf(numero),
                "Version %d de la fiche publiée.".formatted(numero));
    }

    @PostMapping("/usagers/{identifiantUsager}/remises")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse remettre(HttpServletRequest requete,
                                                  @PathVariable UUID identifiantUsager,
                                                  @Valid @RequestBody DemandeRemise demande) {
        String identifiant = gererLeContenuEducatif.remettre(contexte(requete),
                new IdentifiantUsager(identifiantUsager), demande.codeFiche());
        return new EspaceUsagerController.Accuse(identifiant, "Fiche remise à l'usager.");
    }

    @GetMapping("/usagers/{identifiantUsager}/remises")
    public List<GererLeContenuEducatif.VueRemise> mesFiches(HttpServletRequest requete,
                                                            @PathVariable UUID identifiantUsager) {
        return gererLeContenuEducatif.mesFiches(contexte(requete),
                new IdentifiantUsager(identifiantUsager));
    }

    @PostMapping("/remises/{identifiant}/lecture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marquerLue(HttpServletRequest requete, @PathVariable String identifiant) {
        gererLeContenuEducatif.marquerLue(contexte(requete), identifiant);
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
