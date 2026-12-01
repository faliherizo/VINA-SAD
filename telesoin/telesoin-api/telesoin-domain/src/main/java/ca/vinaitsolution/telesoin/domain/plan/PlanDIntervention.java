package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Plan d'intervention d'un usager — PTI, plan de soins, PI, PII, PSI ou autre plan propre à une
 * profession, selon son type (critères 4.2 et 4.11 du Devis, ADR-0030).
 *
 * <p>L'en-tête (type, titre, usager) ne change pas. Le contenu vit dans des versions en ajout seul :
 * chaque révision en ajoute une, complète, datée de son entrée en vigueur et signée de son auteur au
 * sens de la traçabilité — non au sens de la signature électronique, qui relève du critère 4.8. Un
 * élément ne se retire pas : il cesse avec son motif, ou il est atteint.
 */
public final class PlanDIntervention {

    static final int MOTIF_DE_VERSION_MAXIMUM = 500;

    private final EnteteDuPlan entete;
    private final List<VersionDuPlan> versions;

    /**
     * Ce qui identifie le plan et ne change pas.
     *
     * @param demandeDeService demande de services d'où le plan découle, identifiant opaque (lot C), si
     *                         elle est connue; le plan ne la lit pas
     */
    public record EnteteDuPlan(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                               Designation designation) {

        public EnteteDuPlan {
            if (identifiant == null || etablissement == null || usager == null || designation == null) {
                throw new RegleMetierViolee("refus.domaine.plan.plan-porte-identifiant-etablissement-usager-type",
                        "Un plan porte un identifiant, un établissement, un usager et un type.");
            }
        }
    }

    /** Le type et le titre du plan, et ce dont il découle. */
    public record Designation(IdentifiantValeur type, String titre, Optional<UUID> demandeDeService) {

        public Designation {
            Objects.requireNonNull(type, "type de plan");
            titre = TexteDuPlan.exiger(titre, "Le titre du plan", 200);
            demandeDeService = Objects.requireNonNullElse(demandeDeService, Optional.empty());
        }
    }

    /**
     * Ce qu'une version arrête : date d'entrée en vigueur, motif de la révision, éléments, et inscriptions dans les
     * rubriques en registre du gabarit (ADR-0142).
     */
    public record Contenu(LocalDate enVigueurLe, String motif, List<ElementDuPlan> elements,
                          List<EntreeDeRegistre> entrees) {

        /** Un contenu fait de ses seuls éléments. */
        public Contenu(LocalDate enVigueurLe, String motif, List<ElementDuPlan> elements) {
            this(enVigueurLe, motif, elements, List.of());
        }
    }

    /**
     * Ce qui encadre une version : le type du plan, et le gabarit que le plan suit s'il en suit un (ADR-0142). À
     * l'ouverture, c'est celui que le type suit alors; à chaque révision, celui que le plan cite déjà.
     */
    public record Cadre(TypeDePlan type, Optional<GabaritDePlan> gabarit) {

        public Cadre {
            Objects.requireNonNull(type, "type de plan");
            gabarit = Objects.requireNonNullElse(gabarit, Optional.empty());
        }

        /** Un type sans gabarit : la forme libre, comme avant ADR-0142. */
        public static Cadre libre(TypeDePlan type) {
            return new Cadre(type, Optional.empty());
        }

        Optional<ReferenceDeGabarit> reference() {
            return gabarit.map(GabaritDePlan::reference);
        }

        void exigerConforme(VersionDuPlan version) {
            type.exigerConforme(version.elements());
            gabarit.ifPresent(retenu -> retenu.exigerConforme(version));
        }
    }

    /** Qui enregistre une version, et quand. */
    public record Auteur(String compte, Instant instant) {
    }

    private PlanDIntervention(EnteteDuPlan entete, List<VersionDuPlan> versions) {
        this.entete = entete;
        this.versions = new ArrayList<>(versions);
        this.versions.sort(Comparator.comparingInt(VersionDuPlan::numero));
    }

    /**
     * Ouvre un plan avec sa première version. Le type doit être actif : on ne choisit plus un type que
     * l'établissement a retiré de sa liste.
     */
    public static PlanDIntervention ouvrir(EnteteDuPlan entete, TypeDePlan type, Contenu contenu, Auteur auteur) {
        return ouvrir(entete, Cadre.libre(type), contenu, auteur);
    }

    /**
     * Ouvre un plan dans son cadre : la première version cite le gabarit, s'il y en a un, et s'y conforme
     * (ADR-0142).
     */
    public static PlanDIntervention ouvrir(EnteteDuPlan entete, Cadre cadre, Contenu contenu, Auteur auteur) {
        TypeDePlan type = cadre.type();
        if (!type.id().equals(entete.designation().type())) {
            throw new RegleMetierViolee("refus.domaine.plan.type-fourni-celui-plan",
                    "Le type fourni n'est pas celui du plan.");
        }
        if (!type.estActif()) {
            throw new RegleMetierViolee("refus.domaine.plan.desactive-peut-plus-etre-choisi",
                    "« {{type}} » est désactivé et ne peut plus être choisi.",
                    ParametreDeRefus.texte("type", String.valueOf(type.libelle())));
        }
        VersionDuPlan premiere = version(1, contenu, auteur, cadre.reference());
        cadre.exigerConforme(premiere);
        return new PlanDIntervention(entete, List.of(premiere));
    }

    /** Un plan tel que le dépôt l'a lu, avec toutes ses versions. */
    public static PlanDIntervention reconstituer(EnteteDuPlan entete, List<VersionDuPlan> versions) {
        if (versions.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.plan.plan-moins-version", "Un plan a au moins une version.");
        }
        return new PlanDIntervention(entete, versions);
    }

    /**
     * Ajoute une version révisée et la rend.
     *
     * <p>La version lue est celle sur laquelle la personne a travaillé : si une autre a été enregistrée
     * depuis, la révision est refusée plutôt que d'écraser ce que l'autre a écrit. Chaque élément de la
     * version précédente doit figurer dans la nouvelle — cessé ou atteint s'il le faut —, et la date
     * d'entrée en vigueur ne recule pas devant celle de la version précédente : la chronologie du plan
     * reste lisible dans l'ordre des versions.
     */
    public VersionDuPlan reviser(TypeDePlan type, int versionLue, Contenu contenu, Auteur auteur) {
        return reviser(Cadre.libre(type), versionLue, contenu, auteur);
    }

    /**
     * Révise le plan dans son cadre. Le gabarit fourni doit être celui que le plan cite : un plan garde la structure
     * avec laquelle il a été ouvert, même si le type en suit désormais une autre (ADR-0142). Une inscription en
     * registre ne se retire ni ne se réécrit; elle se clôt.
     */
    public VersionDuPlan reviser(Cadre cadre, int versionLue, Contenu contenu, Auteur auteur) {
        VersionDuPlan derniere = derniere();
        if (versionLue != derniere.numero()) {
            throw new RegleMetierViolee("refus.domaine.plan.autre-version-ete-enregistree-depuis-vous-avez",
                    "Une autre version ({{derniere}}) a été enregistrée depuis que vous avez ouvert la version {{versionLue}} : relisez le plan avant de le réviser.",
                    ParametreDeRefus.texte("derniere", String.valueOf(derniere.numero())),
                    ParametreDeRefus.texte("versionLue", String.valueOf(versionLue)));
        }
        if (!cadre.reference().equals(derniere.registres().gabarit())) {
            throw new RegleMetierViolee("refus.domaine.plan.gabarit-fourni-celui-plan",
                    "Le gabarit fourni n'est pas celui que ce plan suit.");
        }
        VersionDuPlan nouvelle = version(derniere.numero() + 1, contenu, auteur, cadre.reference());
        exigerLaContinuite(derniere, nouvelle);
        cadre.exigerConforme(nouvelle);
        versions.add(nouvelle);
        return nouvelle;
    }

    /** Une passation : qui part, qui reçoit, à compter de quand et pourquoi, en clair. */
    public record Passation(String sortant, Responsable entrant, LocalDate dateDEffet, String motif) {

        public Passation {
            if (sortant == null || sortant.isBlank() || entrant == null
                    || entrant.nature() != Responsable.Nature.INTERVENANT) {
                throw new RegleMetierViolee("refus.domaine.plan.passation-va-intervenant-autre",
                        "Une passation va d'un intervenant à un autre.");
            }
            if (dateDEffet == null || motif == null || motif.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.plan.passation-date-effet-motif",
                        "Une passation a une date d'effet et un motif.");
            }
        }
    }

    /** Vrai si la dernière version confie au moins un élément actif à ce compte (critère 5.12). */
    public boolean estConfieA(String compte) {
        return derniere().elements().stream().anyMatch(element -> element.estConfieA(compte));
    }

    /**
     * Confie à l'intervenant qui reçoit les éléments actifs que porte celui qui part, par une nouvelle version
     * (critère 5.12, ADR-0058) : le plan garde l'historique de qui portait quoi, et la version dit pourquoi. Elle
     * entre en vigueur à la date d'effet, ou à celle de la dernière version si celle-ci est plus tardive — la
     * chronologie du plan ne recule pas.
     */
    public VersionDuPlan confier(TypeDePlan type, Passation passation, Auteur auteur) {
        return confier(Cadre.libre(type), passation, auteur);
    }

    /** Le transfert de charge d'un plan qui suit un gabarit : ses inscriptions en registre suivent telles quelles. */
    public VersionDuPlan confier(Cadre cadre, Passation passation, Auteur auteur) {
        if (!estConfieA(passation.sortant())) {
            throw new RegleMetierViolee("refus.domaine.plan.plan-confie-aucun-element-actif-intervenant-part",
                    "Ce plan ne confie aucun élément actif à l'intervenant qui part.");
        }
        VersionDuPlan derniere = derniere();
        LocalDate enVigueurLe = passation.dateDEffet().isBefore(derniere.enVigueurLe()) ? derniere.enVigueurLe()
                : passation.dateDEffet();
        List<ElementDuPlan> elements = derniere.elements().stream()
                .map(element -> element.confier(passation.sortant(), passation.entrant())).toList();
        String motif = "Transfert de charge à %s : %s".formatted(passation.entrant().libelle(), passation.motif());
        // Le motif du transfert, précision comprise, peut dépasser ce qu'une version garde : le transfert garde le
        // texte entier à son rapport, la version en garde le début.
        if (motif.length() > MOTIF_DE_VERSION_MAXIMUM) {
            motif = motif.substring(0, MOTIF_DE_VERSION_MAXIMUM - 1) + "…";
        }
        return reviser(cadre, derniere.numero(),
                new Contenu(enVigueurLe, motif, elements, derniere.registres().entrees()), auteur);
    }

    private static void exigerLaContinuite(VersionDuPlan derniere, VersionDuPlan nouvelle) {
        boolean elementRetire = derniere.elements().stream()
                .anyMatch(element -> nouvelle.element(element.cle()).isEmpty());
        if (elementRetire) {
            throw new RegleMetierViolee("refus.domaine.plan.element-retire-plan-indiquez-cesse-avec-son",
                    "Un élément ne se retire pas d'un plan : indiquez qu'il est cessé, avec son "
                    + "motif, ou atteint.");
        }
        boolean inscriptionAlteree = derniere.registres().entrees().stream().anyMatch(anterieure ->
                nouvelle.registres().entree(anterieure.cle()).filter(entree -> entree.prolonge(anterieure)).isEmpty());
        if (inscriptionAlteree) {
            throw new RegleMetierViolee("refus.domaine.plan.inscription-ni-retiree-ni-reecrite",
                    "Une inscription au registre ne se retire ni ne se réécrit, et une clôture est définitive : "
                    + "clôturez-la, datée et paraphée, puis inscrivez-en une nouvelle.");
        }
        if (nouvelle.enVigueurLe().isBefore(derniere.enVigueurLe())) {
            throw new RegleMetierViolee("refus.domaine.plan.version-entre-vigueur-plus-tot-date-version",
                    "La version entre en vigueur au plus tôt le {{derniere}}, date de la version précédente.",
                    ParametreDeRefus.texte("derniere", String.valueOf(derniere.enVigueurLe())));
        }
        if (ComparaisonDeVersions.entre(derniere, nouvelle).estSansChangement()) {
            throw new RegleMetierViolee("refus.domaine.plan.rien-change-rapport-version-aucune-version-ajoutee",
                    "Rien ne change par rapport à la version {{derniere}} : aucune version n'est ajoutée.",
                    ParametreDeRefus.texte("derniere", String.valueOf(derniere.numero())));
        }
    }

    private static VersionDuPlan version(int numero, Contenu contenu, Auteur auteur,
                                         Optional<ReferenceDeGabarit> gabarit) {
        return new VersionDuPlan(numero,
                new VersionDuPlan.Enregistrement(contenu.enVigueurLe(), auteur.compte(), auteur.instant()),
                Optional.ofNullable(contenu.motif()), contenu.elements(),
                new RegistresDeLaVersion(gabarit, contenu.entrees()));
    }

    public EnteteDuPlan entete() {
        return entete;
    }

    public UUID identifiant() {
        return entete.identifiant();
    }

    public IdentifiantEtablissement etablissement() {
        return entete.etablissement();
    }

    public IdentifiantUsager usager() {
        return entete.usager();
    }

    public List<VersionDuPlan> versions() {
        return List.copyOf(versions);
    }

    public VersionDuPlan premiere() {
        return versions.getFirst();
    }

    public VersionDuPlan derniere() {
        return versions.getLast();
    }

    /** La version de ce numéro, ou le refus de la trouver. */
    public VersionDuPlan version(int numero) {
        return versions.stream().filter(version -> version.numero() == numero).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.domaine.plan.plan-version",
                        "Le plan n'a pas de version {{numero}}.",
                        ParametreDeRefus.texte("numero", String.valueOf(numero))));
    }

    /** La version en vigueur à cette date, s'il y en a une : la plus récente dont la date est arrivée. */
    public Optional<VersionDuPlan> enVigueurAu(LocalDate jour) {
        return versions.reversed().stream().filter(version -> !version.enVigueurLe().isAfter(jour)).findFirst();
    }

    /**
     * La version à remettre à l'usager (addenda 1, Q19; ADR-0179) : celle qu'on désigne, sinon celle qui est en vigueur
     * ce jour-là, sinon la plus récente — un plan dont aucune version n'est encore en vigueur se remet tel qu'il
     * entrera en vigueur.
     */
    public VersionDuPlan versionARemettre(Optional<Integer> numero, LocalDate jour) {
        return numero.map(this::version).orElseGet(() -> enVigueurAu(jour).orElseGet(this::derniere));
    }

    /** Situation de cette version à cette date. */
    public SituationDeLaVersion situation(VersionDuPlan version, LocalDate jour) {
        if (version.enVigueurLe().isAfter(jour)) {
            return SituationDeLaVersion.A_VENIR;
        }
        return enVigueurAu(jour).filter(enVigueur -> enVigueur.numero() == version.numero()).isPresent()
                ? SituationDeLaVersion.EN_VIGUEUR : SituationDeLaVersion.REMPLACEE;
    }

    /** Ce qui a changé de la version {@code de} à la version {@code a}, plus récente. */
    public ComparaisonDeVersions comparer(int de, int a) {
        return ComparaisonDeVersions.entre(version(de), version(a));
    }

    /** Ce que la version a changé par rapport à la précédente; la première version ajoute tout. */
    public List<ComparaisonDeVersions.Changement> changementsApportesPar(VersionDuPlan version) {
        if (version.numero() == 1) {
            return version.elements().stream()
                    .map(element -> new ComparaisonDeVersions.Changement(element.cle(),
                            ComparaisonDeVersions.Nature.AJOUTE, element.objectif(), List.of()))
                    .toList();
        }
        return comparer(version.numero() - 1, version.numero()).changements();
    }
}
