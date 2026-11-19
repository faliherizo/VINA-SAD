package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.organisation.GererLesParametresLocaux;
import ca.vinaitsolution.telesoin.application.organisation.RattacherLesIntervenants;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rattachement des intervenants et paramètres par territoire ou par unité (critère 1.3 du Devis,
 * ADR-0024). Les droits se décident par permission dans les cas d'utilisation; la porte du transport
 * admet toute personne authentifiée sur {@code /api/organisation/**}.
 */
@RestController
@RequestMapping("/api/organisation")
public class SocleOrganisationnelController {

    private final RattacherLesIntervenants intervenants;
    private final GererLesParametresLocaux parametres;
    private final FournisseurContexte fournisseurContexte;

    public SocleOrganisationnelController(RattacherLesIntervenants intervenants, GererLesParametresLocaux parametres,
                                          FournisseurContexte fournisseurContexte) {
        this.intervenants = intervenants;
        this.parametres = parametres;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Unité d'attache; vide ou absente, elle retire le port d'attache. */
    public record DemandePortDAttache(String codePointDeService) {
    }

    /** Niveau {@code TERRITOIRE} ou {@code UNITE}; valeur vide : retour à la valeur héritée. */
    public record DemandeSurcharge(@NotBlank String niveau, @NotBlank String code, String valeur,
                                   LocalDate effectifDu) {
    }

    @GetMapping("/rattachements/intervenants")
    public List<RattacherLesIntervenants.VueIntervenant> intervenants(HttpServletRequest requete) {
        return intervenants.lister(contexte(requete));
    }

    @PutMapping("/rattachements/intervenants/{intervenant}/port-d-attache")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void fixerLePortDAttache(HttpServletRequest requete, @PathVariable String intervenant,
                                    @RequestBody DemandePortDAttache demande) {
        intervenants.fixerLePortDAttache(contexte(requete), intervenant, demande.codePointDeService());
    }

    @GetMapping("/parametres-locaux")
    public List<GererLesParametresLocaux.VueModuleLocal> parametresLocaux(HttpServletRequest requete) {
        return parametres.lister(contexte(requete));
    }

    @PutMapping("/parametres-locaux/{module}/{cle}")
    public GererLesParametresLocaux.VueSurcharge surcharger(HttpServletRequest requete, @PathVariable String module,
                                                           @PathVariable String cle,
                                                           @Valid @RequestBody DemandeSurcharge demande) {
        return parametres.surcharger(contexte(requete), module, cle, new GererLesParametresLocaux.CommandeSurcharge(
                demande.niveau(), demande.code(), demande.valeur(), demande.effectifDu()));
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
