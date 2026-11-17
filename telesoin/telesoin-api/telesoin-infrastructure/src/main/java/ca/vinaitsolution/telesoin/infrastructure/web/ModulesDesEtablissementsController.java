package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.GererLesModulesDuTenant;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** US-104 — modules offerts à un établissement, gérés par l'exploitant. */
@RestController
@RequestMapping("/api/exploitation/etablissements/{code}/modules")
public class ModulesDesEtablissementsController {

    private final GererLesModulesDuTenant gerer;
    private final FournisseurContexte fournisseurContexte;

    public ModulesDesEtablissementsController(GererLesModulesDuTenant gerer,
                                              FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Date d'effet facultative : aujourd'hui si elle est omise. */
    public record DemandeDeBascule(LocalDate aPartirDu) {
    }

    @GetMapping
    public List<GererLesModulesDuTenant.VueModuleDuTenant> lister(HttpServletRequest requete,
                                                                  @PathVariable String code) {
        return gerer.lister(fournisseurContexte.depuis(requete), code);
    }

    @PostMapping("/{cle}/activation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activer(HttpServletRequest requete, @PathVariable String code,
                        @PathVariable String cle, @RequestBody(required = false) DemandeDeBascule demande) {
        gerer.activer(fournisseurContexte.depuis(requete), code, cle, dateDe(demande));
    }

    @PostMapping("/{cle}/desactivation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactiver(HttpServletRequest requete, @PathVariable String code,
                           @PathVariable String cle,
                           @RequestBody(required = false) DemandeDeBascule demande) {
        gerer.desactiver(fournisseurContexte.depuis(requete), code, cle, dateDe(demande));
    }

    private static LocalDate dateDe(DemandeDeBascule demande) {
        return demande == null ? null : demande.aPartirDu();
    }
}
