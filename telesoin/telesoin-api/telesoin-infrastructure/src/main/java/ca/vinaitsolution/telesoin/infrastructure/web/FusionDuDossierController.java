package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * La fusion autour d'un dossier, et la vue regroupée du dossier conservé (critère 19.7, US-637, ADR-0243). Les droits
 * et la présentation retenue par l'établissement se décident dans le cas d'utilisation.
 */
@RestController
@RequestMapping("/api/registre-usagers/{identifiant}/fusion")
public class FusionDuDossierController {

    private final ConsulterLaFusionDuDossier fusion;
    private final FournisseurContexte fournisseurContexte;

    public FusionDuDossierController(ConsulterLaFusionDuDossier fusion, FournisseurContexte fournisseurContexte) {
        this.fusion = fusion;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public ConsulterLaFusionDuDossier.VueFusion fusion(HttpServletRequest requete, @PathVariable UUID identifiant) {
        return fusion.fusion(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiant));
    }

    @GetMapping("/vue-regroupee")
    public Page<ConsulterLaFusionDuDossier.VueElementRegroupe> vueRegroupee(
            HttpServletRequest requete, @PathVariable UUID identifiant,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int taille) {
        return fusion.vueRegroupee(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiant),
                new Pagination(page, taille));
    }
}
