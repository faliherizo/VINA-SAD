package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plan.AdministrerLesGabaritsDePlan;
import ca.vinaitsolution.telesoin.application.plan.RedigerLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plan.ChampDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeChamp;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeSection;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.SectionDuGabarit;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Gabarits de plan d'intervention (critère 4.2 du Devis, point ambigu 4.2, ADR-0142) : l'établissement importe une
 * définition — après l'avoir relue en aperçu —, lit les versions et active une version pour un type de plan; la
 * rédaction lit le gabarit que suivra un plan du type choisi.
 *
 * <p>Le corps d'un import est le contenu même d'un fichier de gabarit ({@code format}
 * « telesoin.gabarit-de-plan/1 »), tel que les gabarits de départ du dépôt ({@code telesoin/gabarits-de-plan}) le
 * donnent. Les bornes sont posées ici, à la frontière; le domaine vérifie la structure. Il n'y a ni modification ni
 * suppression : la base ne les admet pas.
 */
@RestController
@Validated
@RequestMapping("/api/plans-d-intervention")
public class GabaritsDePlanController {

    private final AdministrerLesGabaritsDePlan administrer;
    private final RedigerLesPlansDIntervention rediger;
    private final FournisseurContexte fournisseurContexte;

    public GabaritsDePlanController(AdministrerLesGabaritsDePlan administrer, RedigerLesPlansDIntervention rediger,
                                    FournisseurContexte fournisseurContexte) {
        this.administrer = administrer;
        this.rediger = rediger;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Libellés français (obligatoire) et anglais (facultatif). */
    public record DemandeDeLibelles(@NotBlank @Size(max = 120) String fr, @Size(max = 120) String en) {

        Libelles libelles() {
            return new Libelles(fr, en);
        }
    }

    /** Un champ : code, libellés, nature ({@code TEXTE}, {@code DATE}, {@code HEURE}) et obligation. */
    public record DemandeDeChamp(@NotBlank @Size(max = 64) String code, @NotNull @Valid DemandeDeLibelles libelles,
                                 @NotNull NatureDeChamp nature, boolean obligatoire) {
    }

    /**
     * Une section : {@code ELEMENTS} renomme les champs des éléments du plan; {@code REGISTRE} définit ses champs et,
     * si ses inscriptions se closent, le libellé de la clôture.
     */
    public record DemandeDeSection(@NotBlank @Size(max = 64) String code, @NotNull @Valid DemandeDeLibelles libelles,
                                   @NotNull NatureDeSection nature, boolean obligatoire,
                                   @Valid DemandeDeLibelles cloture,
                                   @Size(max = 20) List<@Valid @NotNull DemandeDeChamp> champs) {
    }

    /** Un fichier de gabarit, tel quel. */
    public record DemandeDeGabarit(@NotNull @Pattern(regexp = "telesoin\\.gabarit-de-plan/1") String format,
                                   @NotBlank @Size(max = 64) String code, @NotNull @Valid DemandeDeLibelles libelles,
                                   @Size(max = 500) String source, boolean aConfirmer,
                                   @NotNull @Size(min = 1, max = 20) List<@Valid @NotNull DemandeDeSection> sections) {
    }

    /** La version qu'un type suivra; sans code, le type revient à sa forme libre. */
    public record DemandeDActivation(@Size(max = 64) String code, @Min(1) Integer version) {
    }

    @GetMapping("/gabarits")
    public VuesDesGabarits.VueGabaritsDePlan gabarits(HttpServletRequest requete) {
        return administrer.gabarits(contexte(requete));
    }

    /** Le gabarit tel qu'il serait importé, vérifié, sans rien enregistrer. */
    @PostMapping("/gabarits/apercu")
    public VuesDesGabarits.VueApercuDuGabarit apercu(HttpServletRequest requete,
                                                     @Valid @RequestBody DemandeDeGabarit demande) {
        return administrer.apercu(contexte(requete), demande.code(), definition(demande));
    }

    @PostMapping("/gabarits")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDesGabarits.VueGabarit importer(HttpServletRequest requete, @Valid @RequestBody DemandeDeGabarit demande) {
        return administrer.importer(contexte(requete), demande.code(), definition(demande));
    }

    @PutMapping("/gabarits/activations/{type}")
    public VuesDesGabarits.VueActivation activer(HttpServletRequest requete, @PathVariable UUID type,
                                                 @Valid @RequestBody DemandeDActivation demande) {
        Optional<ReferenceDeGabarit> gabarit = demande.code() == null || demande.code().isBlank() ? Optional.empty()
                : Optional.of(new ReferenceDeGabarit(demande.code(), demande.version() == null ? 0 : demande.version()));
        return administrer.activer(contexte(requete), type, gabarit);
    }

    /** Le gabarit que suivra un plan de ce type ouvert maintenant; {@code gabarit} nul pour la forme libre. */
    @GetMapping("/types/{type}/gabarit")
    public VuesDesGabarits.VueGabaritApplicable gabaritApplicable(HttpServletRequest requete, @PathVariable UUID type) {
        return rediger.gabaritApplicable(contexte(requete), type);
    }

    private static GabaritDePlan.Definition definition(DemandeDeGabarit demande) {
        return new GabaritDePlan.Definition(new GabaritDePlan.Presentation(demande.libelles().libelles(),
                Optional.ofNullable(demande.source()), demande.aConfirmer()),
                demande.sections().stream().map(GabaritsDePlanController::section).toList());
    }

    private static SectionDuGabarit section(DemandeDeSection demande) {
        List<DemandeDeChamp> champs = demande.champs() == null ? List.of() : demande.champs();
        return new SectionDuGabarit(demande.code(), demande.libelles().libelles(), demande.nature(),
                demande.obligatoire(), champs.stream().map(champ -> new ChampDuGabarit(champ.code(),
                champ.libelles().libelles(), champ.nature(), champ.obligatoire())).toList(),
                Optional.ofNullable(demande.cloture()).map(DemandeDeLibelles::libelles));
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
