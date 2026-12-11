package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.organisation.GererLesParametresLocaux;
import ca.vinaitsolution.telesoin.application.organisation.RattacherLesIntervenants;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import io.swagger.v3.oas.annotations.Operation;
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
    @Operation(summary = "Paramètres réglables par territoire et par unité",
            description = "Chaque module actif et ses paramètres localisables, nommés par leur libellé : valeur et "
                    + "provenance en chaque territoire et unité (unité, puis territoire, puis établissement, puis "
                    + "défaut du module), historique des surcharges. Depuis US-613 (ADR-0214), en plus de la charge de "
                    + "cas cible et des trois règles de travail : la gravité de chaque conflit de planification et la "
                    + "tolérance d'écart de route (lues à l'unité de l'équipe), le seuil de note tardive et les délais "
                    + "cibles de prise en charge (lus au territoire de résidence de l'usager), la durée hors ligne du "
                    + "paquet de tournée (lue au port d'attache de l'intervenante). Réservé à l'administration (403 "
                    + "sinon).")
    public List<GererLesParametresLocaux.VueModuleLocal> parametresLocaux(HttpServletRequest requete) {
        return parametres.lister(contexte(requete));
    }

    @PutMapping("/parametres-locaux/{module}/{cle}")
    @Operation(summary = "Fixer un paramètre pour un territoire ou une unité",
            description = "Ajoute une surcharge datée (aujourd'hui au plus tôt) à l'historique; une valeur vide rend le "
                    + "lieu à la valeur héritée. 422 si le paramètre vaut pour tout l'établissement (non localisable), "
                    + "si la valeur sort de ses bornes ou de ses choix, si la date est passée ou si le lieu est "
                    + "désactivé; 404 si le lieu ou le module est inconnu.")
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
