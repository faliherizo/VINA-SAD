package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLeCatalogue;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesModulesDuTenant;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * ADR-0204 — l'espace de super-administration de l'établissement règle ses propres modules.
 *
 * <p>L'adresse ne porte aucun code d'établissement : celui du contexte fait foi, si bien qu'aucune saisie ne
 * peut viser un établissement voisin.
 */
@RestController
@RequestMapping("/api/etablissement/modules")
public class ModulesDeMonEtablissementController {

    private final GererLesModulesDuTenant gerer;
    private final ConsulterLeCatalogue catalogue;
    private final FournisseurContexte fournisseurContexte;

    public ModulesDeMonEtablissementController(GererLesModulesDuTenant gerer, ConsulterLeCatalogue catalogue,
                                               FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.catalogue = catalogue;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/libelles")
    public List<ConsulterLeCatalogue.LibelleDeModule> libelles(HttpServletRequest requete) {
        return catalogue.libellesPourMonEtablissement(fournisseurContexte.depuis(requete));
    }

    @GetMapping
    public List<GererLesModulesDuTenant.VueModuleDuTenant> lister(HttpServletRequest requete) {
        return gerer.listerLesMiens(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/{cle}/activation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activer(HttpServletRequest requete, @PathVariable String cle,
                        @RequestBody(required = false) ModulesDesEtablissementsController.DemandeDeBascule demande) {
        gerer.activerLeMien(fournisseurContexte.depuis(requete), cle, demande == null ? null : demande.aPartirDu());
    }

    @PostMapping("/{cle}/desactivation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactiver(HttpServletRequest requete, @PathVariable String cle,
                           @RequestBody(required = false) ModulesDesEtablissementsController.DemandeDeBascule demande) {
        gerer.desactiverLeMien(fournisseurContexte.depuis(requete), cle,
                demande == null ? null : demande.aPartirDu());
    }
}
