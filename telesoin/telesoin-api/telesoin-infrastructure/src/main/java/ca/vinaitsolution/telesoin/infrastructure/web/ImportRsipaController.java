package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.GererLeFormatRsipa;
import ca.vinaitsolution.telesoin.application.usager.ImporterLesEvaluationsRsipa;
import ca.vinaitsolution.telesoin.application.usager.RapportDImportRsipa;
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
 * Import des évaluations du RSIPA d'un fichier CSV (addenda 1, Q13; ADR-0177) : le format de l'établissement, l'essai
 * à blanc d'un fichier et son versement. Le fichier arrive en base64 dans le corps et n'est jamais conservé; sa taille,
 * son encodage et son contenu se valident dans le domaine, qui dit quoi corriger. Les droits se décident dans les cas
 * d'utilisation, sous la permission de l'import.
 */
@RestController
@RequestMapping("/api/registre-usagers/rsipa")
public class ImportRsipaController {

    private final GererLeFormatRsipa format;
    private final ImporterLesEvaluationsRsipa importer;
    private final FournisseurContexte fournisseurContexte;

    public ImportRsipaController(GererLeFormatRsipa format, ImporterLesEvaluationsRsipa importer,
                                 FournisseurContexte fournisseurContexte) {
        this.format = format;
        this.importer = importer;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/format")
    public GererLeFormatRsipa.VueFormatRsipa consulterLeFormat(HttpServletRequest requete) {
        return format.consulter(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/format")
    @ResponseStatus(HttpStatus.CREATED)
    public GererLeFormatRsipa.VueFormatRsipa decrireLeFormat(HttpServletRequest requete,
                                                            @RequestBody GererLeFormatRsipa.CommandeFormat commande) {
        return format.decrire(fournisseurContexte.depuis(requete), commande);
    }

    @PostMapping("/essais")
    public RapportDImportRsipa essayer(HttpServletRequest requete,
                                       @RequestBody ImporterLesEvaluationsRsipa.CommandeFichier commande) {
        return importer.essayer(fournisseurContexte.depuis(requete), commande);
    }

    @PostMapping("/versements")
    @ResponseStatus(HttpStatus.CREATED)
    public RapportDImportRsipa verser(HttpServletRequest requete,
                                      @RequestBody ImporterLesEvaluationsRsipa.CommandeVersement commande) {
        return importer.verser(fournisseurContexte.depuis(requete), commande);
    }
}
