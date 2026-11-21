package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Le dossier d'un usager tel qu'il sera exporté (critère 3.8 du Devis, ADR-0054) : chaque rubrique que la
 * personne a le droit de lire, avec ses éléments et son historique, et chaque rubrique qu'elle ne contient
 * pas, avec sa raison.
 *
 * <p><strong>Tout ou rien par rubrique</strong>. Une rubrique se lit par sa chronologie et, s'il en a un,
 * par son historique. Si l'une de ces lectures est exclue, la rubrique entière l'est : une rubrique à moitié
 * exportée se lirait comme complète. L'exclusion la première consignée l'emporte — le module inactif est
 * constaté avant le droit.
 *
 * <p><strong>Ordre d'archive</strong> : les rubriques dans l'ordre de {@link RubriqueDuDossier}; dans
 * chacune, les éléments et les modifications du plus ancien au plus récent, comme se lit un dossier papier.
 * Les doublons qu'une source rendrait deux fois ne comptent qu'une fois, comme dans la chronologie.
 *
 * <p>Les pièces jointes ({@link RubriqueExclue#PIECES_JOINTES}) figurent toujours parmi les exclusions :
 * l'application n'en tient aucune.
 */
public final class DossierExporte {

    private final EnTete entete;
    private final List<RubriqueExportee> incluses;
    private final List<RubriqueExclue> exclues;

    /**
     * L'usager, tel que l'archive le nomme. Sans son numéro d'assurance maladie : l'identifiant du registre
     * suffit à rapprocher l'archive du dossier, et un NAM de plus dans un fichier téléchargé est un risque
     * de plus.
     */
    public record UsagerExporte(IdentifiantUsager identifiant, String nom, String prenom, LocalDate dateDeNaissance) {

        public UsagerExporte {
            if (identifiant == null || nom == null || nom.isBlank() || prenom == null || prenom.isBlank()
                    || dateDeNaissance == null) {
                throw new RegleMetierViolee("L'export nomme l'usager : identifiant, nom, prénom et date de naissance.");
            }
        }
    }

    /**
     * @param auteur    l'identifiant du compte qui exporte
     * @param produitLe l'instant de l'export, au fuseau de l'établissement — celui où l'archive date ses faits
     */
    public record EnTete(UsagerExporte usager, IdentifiantEtablissement etablissement, String auteur,
                         ZonedDateTime produitLe) {

        public EnTete {
            if (usager == null || etablissement == null || auteur == null || auteur.isBlank() || produitLe == null) {
                throw new RegleMetierViolee("L'export porte l'usager, l'établissement, son auteur et sa date.");
            }
        }
    }

    /**
     * Une rubrique incluse, ses éléments puis son historique, du plus ancien au plus récent.
     */
    public record RubriqueExportee(RubriqueDuDossier rubrique, List<ElementDeChronologie> elements,
                                   List<ModificationDuDossier> modifications) {

        public RubriqueExportee {
            elements = List.copyOf(elements);
            modifications = List.copyOf(modifications);
        }
    }

    private DossierExporte(EnTete entete, List<RubriqueExportee> incluses, List<RubriqueExclue> exclues) {
        this.entete = entete;
        this.incluses = List.copyOf(incluses);
        this.exclues = List.copyOf(exclues);
    }

    public static Assemblage assembler(EnTete entete) {
        if (entete == null) {
            throw new RegleMetierViolee("L'export porte son en-tête.");
        }
        return new Assemblage(entete);
    }

    public EnTete entete() {
        return entete;
    }

    public List<RubriqueExportee> incluses() {
        return incluses;
    }

    public List<RubriqueExclue> exclues() {
        return exclues;
    }

    /** Ce que les sources ont rendu, rubrique par rubrique, et ce qu'elles n'ont pas pu rendre. */
    public static final class Assemblage {

        private final EnTete entete;
        private final Map<RubriqueDuDossier, List<ElementDeChronologie>> elements =
                new EnumMap<>(RubriqueDuDossier.class);
        private final Map<RubriqueDuDossier, List<ModificationDuDossier>> modifications =
                new EnumMap<>(RubriqueDuDossier.class);
        private final Map<RubriqueDuDossier, RaisonDExclusion> exclusions = new EnumMap<>(RubriqueDuDossier.class);

        private Assemblage(EnTete entete) {
            this.entete = entete;
        }

        /** Ce qu'une source de la chronologie a rendu; ses rubriques sont lues, même vides. */
        public Assemblage chronologieLue(Set<RubriqueDuDossier> rubriques, List<ElementDeChronologie> rendus) {
            rubriques.forEach(rubrique -> elements.computeIfAbsent(rubrique, cle -> new ArrayList<>()));
            rendus.forEach(element -> elements.computeIfAbsent(element.rubrique(), cle -> new ArrayList<>())
                    .add(element));
            return this;
        }

        /** Ce qu'une source de l'historique a rendu; ses rubriques sont lues, même vides. */
        public Assemblage historiqueLu(Set<RubriqueDuDossier> rubriques, List<ModificationDuDossier> rendues) {
            rubriques.forEach(rubrique -> modifications.computeIfAbsent(rubrique, cle -> new ArrayList<>()));
            rendues.forEach(modification -> modifications.computeIfAbsent(modification.rubrique(),
                    cle -> new ArrayList<>()).add(modification));
            return this;
        }

        /** Les rubriques d'une source qui n'a pas été lue, et pourquoi. */
        public Assemblage exclure(Set<RubriqueDuDossier> rubriques, RaisonDExclusion raison) {
            if (raison == null) {
                throw new RegleMetierViolee("Une rubrique exclue de l'export l'est pour une raison.");
            }
            rubriques.forEach(rubrique -> exclusions.putIfAbsent(rubrique, raison));
            return this;
        }

        public DossierExporte dossier() {
            List<RubriqueExportee> incluses = Arrays.stream(RubriqueDuDossier.values())
                    .filter(rubrique -> !exclusions.containsKey(rubrique))
                    .filter(rubrique -> elements.containsKey(rubrique) || modifications.containsKey(rubrique))
                    .map(this::exportee).toList();
            List<RubriqueExclue> exclues = Stream.concat(exclusions.entrySet().stream()
                            .map(exclusion -> RubriqueExclue.de(exclusion.getKey(), exclusion.getValue())),
                    Stream.of(RubriqueExclue.PIECES_JOINTES)).toList();
            return new DossierExporte(entete, incluses, exclues);
        }

        private RubriqueExportee exportee(RubriqueDuDossier rubrique) {
            return new RubriqueExportee(rubrique,
                    ChronologieDuDossier.reunir(elements.getOrDefault(rubrique, List.of())).elements().reversed(),
                    HistoriqueDuDossier.reunir(modifications.getOrDefault(rubrique, List.of())).modifications()
                            .reversed());
        }
    }
}
