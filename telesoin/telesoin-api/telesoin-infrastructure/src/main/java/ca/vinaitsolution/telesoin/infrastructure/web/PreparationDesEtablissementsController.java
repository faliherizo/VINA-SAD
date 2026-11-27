package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.ConsulterLaPreparation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** US-550 (DYN-SA-01 à DYN-SA-05, ADR-0148) — la liste de préparation d'un établissement, lue par l'exploitation. */
@RestController
public class PreparationDesEtablissementsController {

    private final ConsulterLaPreparation consulter;
    private final FournisseurContexte fournisseurContexte;

    public PreparationDesEtablissementsController(ConsulterLaPreparation consulter,
                                                  FournisseurContexte fournisseurContexte) {
        this.consulter = consulter;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/api/exploitation/etablissements/{code}/preparation")
    @Operation(summary = "Préparation d'un établissement avant sa mise en service",
            description = "Cinq points, chacun fait ou à faire : contrat, administrateur actif, contacts de l'organisme "
                    + "(requis); modules au-delà du socle, fournisseur d'identités actif (recommandés). Dit si les points "
                    + "requis sont faits et si l'établissement attend sa mise en service; ne bloque rien. Réservé à "
                    + "l'exploitation (403 sinon); 404 si le code n'est inscrit nulle part.")
    public ConsulterLaPreparation.VuePreparation consulter(HttpServletRequest requete, @PathVariable String code) {
        return consulter.executer(fournisseurContexte.depuis(requete), code);
    }
}
