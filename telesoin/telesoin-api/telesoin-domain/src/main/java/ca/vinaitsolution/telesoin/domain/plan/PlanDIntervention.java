package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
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
                throw new RegleMetierViolee("Un plan porte un identifiant, un établissement, un usager et un type.");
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

    /** Ce qu'une version arrête : date d'entrée en vigueur, motif de la révision, éléments. */
    public record Contenu(LocalDate enVigueurLe, String motif, List<ElementDuPlan> elements) {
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
        if (!type.id().equals(entete.designation().type())) {
            throw new RegleMetierViolee("Le type fourni n'est pas celui du plan.");
        }
        if (!type.estActif()) {
            throw new RegleMetierViolee("« %s » est désactivé et ne peut plus être choisi.".formatted(type.libelle()));
        }
        VersionDuPlan premiere = version(1, contenu, auteur);
        type.exigerConforme(premiere.elements());
        return new PlanDIntervention(entete, List.of(premiere));
    }

    /** Un plan tel que le dépôt l'a lu, avec toutes ses versions. */
    public static PlanDIntervention reconstituer(EnteteDuPlan entete, List<VersionDuPlan> versions) {
        if (versions.isEmpty()) {
            throw new RegleMetierViolee("Un plan a au moins une version.");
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
        VersionDuPlan derniere = derniere();
        if (versionLue != derniere.numero()) {
            throw new RegleMetierViolee(("Une autre version (%d) a été enregistrée depuis que vous avez ouvert la "
                    + "version %d : relisez le plan avant de le réviser.").formatted(derniere.numero(), versionLue));
        }
        VersionDuPlan nouvelle = version(derniere.numero() + 1, contenu, auteur);
        exigerLaContinuite(derniere, nouvelle);
        type.exigerConforme(nouvelle.elements());
        versions.add(nouvelle);
        return nouvelle;
    }

    private static void exigerLaContinuite(VersionDuPlan derniere, VersionDuPlan nouvelle) {
        boolean elementRetire = derniere.elements().stream()
                .anyMatch(element -> nouvelle.element(element.cle()).isEmpty());
        if (elementRetire) {
            throw new RegleMetierViolee("Un élément ne se retire pas d'un plan : indiquez qu'il est cessé, avec son "
                    + "motif, ou atteint.");
        }
        if (nouvelle.enVigueurLe().isBefore(derniere.enVigueurLe())) {
            throw new RegleMetierViolee("La version entre en vigueur au plus tôt le %s, date de la version précédente."
                    .formatted(derniere.enVigueurLe()));
        }
        if (ComparaisonDeVersions.entre(derniere, nouvelle).estSansChangement()) {
            throw new RegleMetierViolee("Rien ne change par rapport à la version %d : aucune version n'est ajoutée."
                    .formatted(derniere.numero()));
        }
    }

    private static VersionDuPlan version(int numero, Contenu contenu, Auteur auteur) {
        return new VersionDuPlan(numero,
                new VersionDuPlan.Enregistrement(contenu.enVigueurLe(), auteur.compte(), auteur.instant()),
                Optional.ofNullable(contenu.motif()), contenu.elements());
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
                .orElseThrow(() -> new RessourceIntrouvable("Le plan n'a pas de version %d.".formatted(numero)));
    }

    /** La version en vigueur à cette date, s'il y en a une : la plus récente dont la date est arrivée. */
    public Optional<VersionDuPlan> enVigueurAu(LocalDate jour) {
        return versions.reversed().stream().filter(version -> !version.enVigueurLe().isAfter(jour)).findFirst();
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
