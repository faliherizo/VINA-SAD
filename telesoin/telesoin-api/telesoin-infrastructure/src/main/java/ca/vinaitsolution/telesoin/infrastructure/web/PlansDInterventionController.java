package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plan.CiblerLesTypesDePlan;
import ca.vinaitsolution.telesoin.application.plan.ConsulterLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.RedigerLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Plans d'intervention d'un usager (critères 4.2 et 4.11 du Devis, ADR-0030) : lire les plans, en ouvrir
 * un, le réviser par une nouvelle version, lire une version et comparer deux versions. Il n'y a ni
 * modification ni suppression : la base ne les admet pas. Les droits se décident par permission dans les
 * cas d'utilisation; les entrées sont bornées ici, à la frontière, comme dans la base.
 *
 * <p>Les types proposés à l'ouverture suivent la règle de consignation de chaque type (critère 4.1) et son
 * ciblage (critère 4.9), que l'établissement définit ici (ADR-0056).
 */
@RestController
@Validated
@RequestMapping("/api/plans-d-intervention")
public class PlansDInterventionController {

    private final ConsulterLesPlansDIntervention consulter;
    private final RedigerLesPlansDIntervention rediger;
    private final CiblerLesTypesDePlan cibler;
    private final FournisseurContexte fournisseurContexte;

    public PlansDInterventionController(ConsulterLesPlansDIntervention consulter, RedigerLesPlansDIntervention rediger,
                                        CiblerLesTypesDePlan cibler, FournisseurContexte fournisseurContexte) {
        this.consulter = consulter;
        this.rediger = rediger;
        this.cibler = cibler;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Un responsable : {@code reference} pour un intervenant ou une équipe, {@code libelle} pour un partenaire. */
    public record DemandeDeResponsable(@NotNull Responsable.Nature nature, @Size(max = 128) String reference,
                                       @Size(max = 200) String libelle) {
    }

    /** Un élément du plan; {@code cle} est absente pour un élément nouveau. */
    public record DemandeDElement(UUID cle, @NotBlank @Size(max = 1000) String problematique, UUID problemeDeSante,
                                  @NotBlank @Size(max = 1000) String objectif, @NotBlank @Size(max = 2000) String moyens,
                                  @Size(max = 10) List<@Valid @NotNull DemandeDeResponsable> responsables,
                                  LocalDate echeance, @Size(max = 1000) String resultatAttendu,
                                  @Size(max = 1000) String resultatAtteint, @NotNull EtatDeLElement etat,
                                  @Size(max = 500) String motifDeCessation) {
    }

    /**
     * Une inscription dans une rubrique en registre du gabarit que le plan suit (ADR-0142); {@code cle} est absente
     * pour une inscription nouvelle, que le serveur numérote. {@code valeurs} : les champs remplis, par code.
     */
    public record DemandeDInscription(UUID cle, @NotBlank @Size(max = 64) String section,
                                      @NotNull LocalDate inscriteLe, @NotBlank @Size(max = 8) String initiales,
                                      @Size(max = 20) Map<@NotBlank @Size(max = 64) String, @Size(max = 1000) String>
                                              valeurs,
                                      LocalDate closeLe, @Size(max = 8) String closePar) {
    }

    /** Le contenu d'une version : au moins un élément, ou une inscription si le plan suit un gabarit (ADR-0142). */
    public record DemandeDeContenu(@NotNull LocalDate enVigueurLe, @Size(max = 500) String motif,
                                   @NotNull @Size(max = 50) List<@Valid @NotNull DemandeDElement> elements,
                                   @Size(max = 200) List<@Valid @NotNull DemandeDInscription> inscriptions) {

        @JsonIgnore
        @AssertTrue(message = "Une version porte au moins un élément ou une inscription.")
        public boolean isNonVide() {
            return !elements.isEmpty() || inscriptions != null && !inscriptions.isEmpty();
        }
    }

    /**
     * {@code type} : identifiant d'une valeur du référentiel « type-de-plan »; {@code demandeDeService} :
     * demande de services d'où découle le plan, facultative — une demande de cet usager que la personne peut lire,
     * parmi {@code demandes-possibles} (ADR-0124); {@code contexteDIntervention} : code du
     * référentiel « contexte-d-intervention » déclaré, facultatif (critère 4.9).
     */
    public record DemandeDOuverture(@NotNull UUID type, @NotBlank @Size(max = 200) String titre, UUID demandeDeService,
                                    @NotNull @Valid DemandeDeContenu contenu,
                                    @Size(max = 64) String contexteDIntervention) {
    }

    /** {@code versionLue} : numéro de la version sur laquelle la révision a été préparée. */
    public record DemandeDeRevision(@Min(1) int versionLue, @NotNull @Valid DemandeDeContenu contenu) {
    }

    public record VersionEnregistree(int numero, String message) {
    }

    @GetMapping("/types")
    public List<VuesDesPlans.VueTypeDePlan> types(HttpServletRequest requete) {
        return consulter.types(contexte(requete));
    }

    /** Le ciblage de chaque type de plan, et les valeurs que chaque dimension peut nommer (critère 4.9). */
    @GetMapping("/ciblages")
    public VuesDesPlans.VueCiblages ciblages(HttpServletRequest requete) {
        return cibler.ciblages(contexte(requete));
    }

    @PutMapping("/ciblages/{type}")
    public VuesDesPlans.VueCiblage cibler(HttpServletRequest requete, @PathVariable UUID type,
                                          @Valid @RequestBody QuestionnaireController.ApplicabiliteSaisie demande) {
        return cibler.cibler(contexte(requete), type, new Applicabilite(demande.professions(), demande.roles(),
                demande.services(), demande.programmes(), demande.territoires(), demande.contextes()));
    }

    /** Les types actifs, proposés ou non à la personne pour cet usager, et pourquoi (critères 4.1 et 4.9). */
    @GetMapping("/usagers/{usager}/types-proposes")
    public List<VuesDesPlans.VueTypePropose> typesProposes(HttpServletRequest requete, @PathVariable UUID usager,
                                                           @RequestParam(required = false) @Size(max = 64)
                                                           String contexte) {
        return rediger.typesProposes(contexte(requete), new IdentifiantUsager(usager), contexte);
    }

    /**
     * Les demandes de services de l'usager d'où un plan peut découler : celles que la personne peut lire (critère
     * 4.2, ADR-0124). L'ouverture n'accepte que l'une d'elles.
     */
    @GetMapping("/usagers/{usager}/demandes-possibles")
    public List<VuesDesPlans.VueDemandeDOrigine> demandesPossibles(HttpServletRequest requete,
                                                                   @PathVariable UUID usager) {
        return rediger.demandesPossibles(contexte(requete), new IdentifiantUsager(usager));
    }

    @GetMapping("/responsables")
    public VuesDesPlans.VueResponsablesPossibles responsables(HttpServletRequest requete) {
        return rediger.responsables(contexte(requete));
    }

    @GetMapping("/usagers/{usager}")
    public List<VuesDesPlans.VueResumeDuPlan> plans(HttpServletRequest requete, @PathVariable UUID usager) {
        return consulter.plans(contexte(requete), new IdentifiantUsager(usager));
    }

    @PostMapping("/usagers/{usager}")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse ouvrir(HttpServletRequest requete, @PathVariable UUID usager,
                                                @Valid @RequestBody DemandeDOuverture demande) {
        UUID plan = rediger.ouvrir(contexte(requete), new IdentifiantUsager(usager),
                new RedigerLesPlansDIntervention.Ouverture(demande.type(), demande.titre(), demande.demandeDeService(),
                        contenu(demande.contenu()), demande.contexteDIntervention()));
        return new EspaceUsagerController.Accuse(plan.toString(), "Plan ouvert, version 1 enregistrée.");
    }

    @GetMapping("/usagers/{usager}/{plan}")
    public VuesDesPlans.VuePlan plan(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable UUID plan) {
        return consulter.plan(contexte(requete), new IdentifiantUsager(usager), plan);
    }

    @PostMapping("/usagers/{usager}/{plan}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public VersionEnregistree reviser(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable UUID plan,
                                      @Valid @RequestBody DemandeDeRevision demande) {
        int numero = rediger.reviser(contexte(requete), new IdentifiantUsager(usager), plan,
                new RedigerLesPlansDIntervention.Revision(demande.versionLue(), contenu(demande.contenu())));
        return new VersionEnregistree(numero, "Version %d enregistrée.".formatted(numero));
    }

    @GetMapping("/usagers/{usager}/{plan}/versions/{numero}")
    public VuesDesPlans.VueVersion version(HttpServletRequest requete, @PathVariable UUID usager,
                                           @PathVariable UUID plan, @PathVariable @Min(1) int numero) {
        return consulter.version(contexte(requete), new IdentifiantUsager(usager), plan, numero);
    }

    @GetMapping("/usagers/{usager}/{plan}/comparaison")
    public VuesDesPlans.VueComparaison comparer(HttpServletRequest requete, @PathVariable UUID usager,
                                                @PathVariable UUID plan, @RequestParam @Min(1) int de,
                                                @RequestParam @Min(1) int a) {
        return consulter.comparer(contexte(requete), new IdentifiantUsager(usager), plan, de, a);
    }

    private static SaisieDesPlans.Contenu contenu(DemandeDeContenu demande) {
        List<DemandeDInscription> inscriptions = demande.inscriptions() == null ? List.of() : demande.inscriptions();
        return new SaisieDesPlans.Contenu(demande.enVigueurLe(), demande.motif(),
                demande.elements().stream().map(PlansDInterventionController::element).toList(),
                inscriptions.stream().map(inscription -> new SaisieDesPlans.SaisieDInscription(inscription.cle(),
                        inscription.section(), inscription.inscriteLe(), inscription.initiales(),
                        inscription.valeurs(), inscription.closeLe(), inscription.closePar())).toList());
    }

    private static SaisieDesPlans.SaisieDElement element(DemandeDElement demande) {
        List<DemandeDeResponsable> responsables = demande.responsables() == null ? List.of() : demande.responsables();
        return new SaisieDesPlans.SaisieDElement(demande.cle(),
                new SaisieDesPlans.SaisieDIntention(demande.problematique(), demande.problemeDeSante(),
                        demande.objectif(), demande.moyens()),
                responsables.stream().map(responsable -> new SaisieDesPlans.SaisieDeResponsable(responsable.nature(),
                        responsable.reference(), responsable.libelle())).toList(),
                new SaisieDesPlans.SaisieDeSuivi(demande.echeance(), demande.resultatAttendu(),
                        demande.resultatAtteint(), demande.etat(), demande.motifDeCessation()));
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
