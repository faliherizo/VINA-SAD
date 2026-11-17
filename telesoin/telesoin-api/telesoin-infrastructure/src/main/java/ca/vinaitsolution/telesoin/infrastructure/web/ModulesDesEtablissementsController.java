package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.ConfigurerUnModule;
import java.util.Map;
import org.springframework.web.bind.annotation.PutMapping;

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
    private final ConfigurerUnModule configurer;
    private final FournisseurContexte fournisseurContexte;

    public ModulesDesEtablissementsController(GererLesModulesDuTenant gerer,
                                              ConfigurerUnModule configurer,
                                              FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.configurer = configurer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Réglages saisis, par clé; un réglage omis reprend sa valeur par défaut. */
    public record DemandeDeConfiguration(Map<String, String> valeurs) {
    }

    @GetMapping("/{cle}/configuration")
    public ConfigurerUnModule.VueConfiguration configuration(HttpServletRequest requete,
                                                             @PathVariable String code,
                                                             @PathVariable String cle) {
        return configurer.consulter(fournisseurContexte.depuis(requete), code, cle);
    }

    @PutMapping("/{cle}/configuration")
    public ConfigurerUnModule.VueConfiguration configurer(HttpServletRequest requete,
                                                          @PathVariable String code,
                                                          @PathVariable String cle,
                                                          @RequestBody DemandeDeConfiguration demande) {
        return configurer.configurer(fournisseurContexte.depuis(requete), code, cle, demande.valeurs());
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
