package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLaGouvernanceDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesAutorisationsIa;
import ca.vinaitsolution.telesoin.application.plateforme.VueAutorisationIa;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S13 (Contrat 10.26) — registre des autorisations d'utiliser l'IA et registre des usages.
 *
 * <p>L'exploitation le tient, sous {@code /api/exploitation} (réservé au super-administrateur par la
 * sécurité); l'établissement le consulte sous {@code /api/gouvernance-ia}, la permission décidant
 * dans le cas d'utilisation.
 */
@RestController
public class GouvernanceIaController {

    private static final String REGISTRE = "/api/exploitation/etablissements/{code}/autorisations-ia";

    private final GererLesAutorisationsIa gerer;
    private final ConsulterLaGouvernanceDeLIa consulter;
    private final FournisseurContexte fournisseurContexte;

    public GouvernanceIaController(GererLesAutorisationsIa gerer, ConsulterLaGouvernanceDeLIa consulter,
                                   FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.consulter = consulter;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping(REGISTRE)
    public ConsulterLaGouvernanceDeLIa.VueGouvernanceIa registre(HttpServletRequest requete,
                                                                 @PathVariable String code) {
        return consulter.pourLExploitation(fournisseurContexte.depuis(requete), code);
    }

    @PostMapping(REGISTRE)
    @ResponseStatus(HttpStatus.CREATED)
    public VueAutorisationIa inscrire(HttpServletRequest requete, @PathVariable String code,
                                      @RequestBody GererLesAutorisationsIa.DemandeDAutorisationIa demande) {
        return gerer.inscrire(fournisseurContexte.depuis(requete), code, demande);
    }

    @PostMapping(REGISTRE + "/{autorisation}/decisions")
    public VueAutorisationIa decider(HttpServletRequest requete, @PathVariable String code,
                                     @PathVariable UUID autorisation,
                                     @RequestBody GererLesAutorisationsIa.DemandeDeDecisionIa demande) {
        return gerer.decider(fournisseurContexte.depuis(requete), code, autorisation, demande);
    }

    @GetMapping("/api/gouvernance-ia")
    public ConsulterLaGouvernanceDeLIa.VueGouvernanceIa pourLEtablissement(HttpServletRequest requete) {
        return consulter.pourLEtablissement(fournisseurContexte.depuis(requete));
    }
}
