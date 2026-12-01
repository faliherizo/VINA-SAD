package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLesEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les évaluations du RSIPA versées au dossier de l'usager, avec leur provenance (addenda 1, Q13; critère 3.2;
 * ADR-0177), sous les droits de la fiche décidés dans le cas d'utilisation.
 */
@RestController
@RequestMapping("/api/registre-usagers/{identifiant}/evaluations-rsipa")
public class EvaluationsRsipaController {

    private final ConsulterLesEvaluationsRsipa evaluations;
    private final FournisseurContexte fournisseurContexte;

    public EvaluationsRsipaController(ConsulterLesEvaluationsRsipa evaluations,
                                      FournisseurContexte fournisseurContexte) {
        this.evaluations = evaluations;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public ConsulterLesEvaluationsRsipa.VueEvaluationsRsipa consulter(HttpServletRequest requete,
                                                                      @PathVariable UUID identifiant) {
        return evaluations.consulter(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiant));
    }
}
