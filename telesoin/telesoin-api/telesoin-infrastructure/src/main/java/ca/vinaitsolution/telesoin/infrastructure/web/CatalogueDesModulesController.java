package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLeCatalogue;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * US-103 — catalogue des modules, en lecture seule (RG-103-1).
 *
 * <p>Aucune écriture n'est exposée : le catalogue est la déclaration du code déployé.
 */
@RestController
@RequestMapping("/api/exploitation/modules")
public class CatalogueDesModulesController {

    private final ConsulterLeCatalogue consulter;
    private final FournisseurContexte fournisseurContexte;

    public CatalogueDesModulesController(ConsulterLeCatalogue consulter,
                                         FournisseurContexte fournisseurContexte) {
        this.consulter = consulter;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public List<ConsulterLeCatalogue.VueModule> lister(HttpServletRequest requete) {
        return consulter.executer(fournisseurContexte.depuis(requete));
    }
}
