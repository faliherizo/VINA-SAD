package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.LireLesPlansPartages;
import ca.vinaitsolution.telesoin.application.partenaire.PartagerLesPlans;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.CommandeAcces;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.CommandeNomination;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePartenairesDuPlan;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePlanAuPortail;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePlanPartage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les partenaires externes nommés au plan d'un usager et leur accès en lecture seule (addenda 1, Q18; critères 4.2 et
 * 8.2; ADR-0178) : l'équipe les nomme, ouvre et retire l'accès; le partenaire lit le plan depuis son portail. Le
 * portail n'a ici que des lectures : aucune adresse n'y écrit un plan. Droits, portée et consentement sont vérifiés
 * dans les cas d'utilisation.
 */
@RestController
public class PartenairesDesPlansController {

    private static final String DU_PLAN = "/api/partenaires-des-plans/usagers/{usager}/plans/{plan}";

    private final PartagerLesPlans partager;
    private final LireLesPlansPartages lire;
    private final FournisseurContexte fournisseurContexte;

    public PartenairesDesPlansController(PartagerLesPlans partager, LireLesPlansPartages lire,
                                         FournisseurContexte fournisseurContexte) {
        this.partager = partager;
        this.lire = lire;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le partenaire du répertoire à nommer, son rôle au plan et, au besoin, sa personne-ressource. */
    public record DemandeNomination(@NotNull UUID partenaire, @NotBlank @Size(max = 300) String role,
                                    @Size(max = 128) String personneRessource) {
    }

    /** La portée et la date de fin de l'accès en lecture seule. */
    public record DemandeAcces(@NotBlank String portee, @NotNull LocalDate jusquAu) {
    }

    /** Le motif d'un retrait. */
    public record DemandeRetrait(@NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping(DU_PLAN)
    public VuePartenairesDuPlan duPlan(HttpServletRequest requete, @PathVariable UUID usager,
                                       @PathVariable String plan) {
        return partager.duPlan(contexte(requete), new IdentifiantUsager(usager), plan);
    }

    @PostMapping(DU_PLAN)
    @ResponseStatus(HttpStatus.CREATED)
    public VuePartenairesDuPlan nommer(HttpServletRequest requete, @PathVariable UUID usager,
                                       @PathVariable String plan, @Valid @RequestBody DemandeNomination demande) {
        return partager.nommer(contexte(requete), new IdentifiantUsager(usager), plan,
                new CommandeNomination(demande.partenaire().toString(), demande.role(), demande.personneRessource()));
    }

    @PostMapping(DU_PLAN + "/nominations/{nomination}/retrait")
    public VuePartenairesDuPlan retirerLaNomination(HttpServletRequest requete, @PathVariable UUID usager,
                                                    @PathVariable String plan, @PathVariable String nomination,
                                                    @Valid @RequestBody DemandeRetrait demande) {
        return partager.retirerLaNomination(contexte(requete), new IdentifiantUsager(usager), plan, nomination,
                demande.motif());
    }

    @PostMapping(DU_PLAN + "/nominations/{nomination}/acces")
    @ResponseStatus(HttpStatus.CREATED)
    public VuePartenairesDuPlan accorder(HttpServletRequest requete, @PathVariable UUID usager,
                                         @PathVariable String plan, @PathVariable String nomination,
                                         @Valid @RequestBody DemandeAcces demande) {
        return partager.accorder(contexte(requete), new IdentifiantUsager(usager), plan, nomination,
                new CommandeAcces(demande.portee(), demande.jusquAu()));
    }

    @PostMapping(DU_PLAN + "/acces/{acces}/retrait")
    public VuePartenairesDuPlan retirerLAcces(HttpServletRequest requete, @PathVariable UUID usager,
                                              @PathVariable String plan, @PathVariable String acces,
                                              @Valid @RequestBody DemandeRetrait demande) {
        return partager.retirerLAcces(contexte(requete), new IdentifiantUsager(usager), plan, acces,
                demande.motif());
    }

    @GetMapping("/api/portail-partenaire/plans")
    public List<VuePlanAuPortail> auPortail(HttpServletRequest requete) {
        return lire.auPortail(contexte(requete));
    }

    @GetMapping("/api/portail-partenaire/plans/{acces}")
    public VuePlanPartage lire(HttpServletRequest requete, @PathVariable String acces) {
        return lire.lire(contexte(requete), acces);
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
