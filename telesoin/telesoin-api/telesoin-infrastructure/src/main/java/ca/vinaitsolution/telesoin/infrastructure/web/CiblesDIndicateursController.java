package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.rapport.GererLesCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Cibles de Santé Québec applicables au SAD (addenda 1, Q33; ADR-0175) : les lire avec leur historique, en déclarer
 * une nouvelle version. Les indicateurs eux-mêmes sont deux rapports du catalogue ({@code /api/rapports/
 * usagers_en_attente_premier_service} et {@code …/duree_attente_premier_service}), filtrables, exportables et
 * détaillés comme les autres. Les droits se décident dans le cas d'utilisation; la saisie se valide dans le domaine.
 */
@RestController
@RequestMapping("/api/rapports/cibles")
public class CiblesDIndicateursController {

    private final GererLesCiblesDIndicateurs cibles;
    private final FournisseurContexte fournisseurContexte;

    public CiblesDIndicateursController(GererLesCiblesDIndicateurs cibles, FournisseurContexte fournisseurContexte) {
        this.cibles = cibles;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public GererLesCiblesDIndicateurs.VueCibles consulter(HttpServletRequest requete) {
        return cibles.consulter(fournisseurContexte.depuis(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesCiblesDIndicateurs.VueCibles declarer(HttpServletRequest requete,
                                                        @RequestBody GererLesCiblesDIndicateurs.CommandeCible commande) {
        return cibles.declarer(fournisseurContexte.depuis(requete), commande);
    }
}
