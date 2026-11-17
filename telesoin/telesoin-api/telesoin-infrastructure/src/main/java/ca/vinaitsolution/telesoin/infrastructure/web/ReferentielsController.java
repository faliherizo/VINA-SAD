package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.VueValeur;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * US-203 — les référentiels, tels que les listes de saisie les lisent (§6.4).
 *
 * <p>Le libellé suit la langue de la requête ({@code Accept-Language}); sans en-tête, le français —
 * langue de la plateforme (Contrat 10.03) —, et non la langue du serveur.
 */
@RestController
@RequestMapping("/api/referentiels/{type}")
public class ReferentielsController {

    private static final String FRANCAIS = "fr-CA";

    private final ConsulterLesReferentiels consulter;
    private final FournisseurContexte fournisseurContexte;

    public ReferentielsController(ConsulterLesReferentiels consulter, FournisseurContexte fournisseurContexte) {
        this.consulter = consulter;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public List<VueValeur> options(HttpServletRequest requete, @PathVariable String type,
                                   @RequestParam(required = false) UUID parent,
                                   @RequestHeader(name = "Accept-Language", defaultValue = FRANCAIS) String langue) {
        return consulter.options(fournisseurContexte.depuis(requete), type, parent, langue);
    }

    @GetMapping("/{id}")
    public VueValeur valeur(HttpServletRequest requete, @PathVariable String type, @PathVariable UUID id,
                            @RequestHeader(name = "Accept-Language", defaultValue = FRANCAIS) String langue) {
        return consulter.resoudre(fournisseurContexte.depuis(requete), type, id, langue);
    }
}
