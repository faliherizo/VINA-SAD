package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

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
 * <p><strong>Pièces jointes</strong> (ADR-0130). Lues par leur source sous ses propres droits, elles sont décrites
 * de la plus ancienne à la plus récente; leur contenu, lu une pièce à la fois au moment où le producteur l'écrit,
 * n'est jamais tenu en entier par le dossier. Une pièce retirée est décrite sans son contenu. Sans source lue, les
 * pièces sont exclues avec leur raison ({@link RubriqueExclue#CODE_PIECES_JOINTES}).
 */
public final class DossierExporte {

    private final EnTete entete;
    private final List<RubriqueExportee> incluses;
    private final List<RubriqueExclue> exclues;
    private final PiecesJointes piecesJointes;
    private final MentionDArchivage archivage;

    /**
     * L'usager, tel que l'archive le nomme. Sans son numéro d'assurance maladie : l'identifiant du registre
     * suffit à rapprocher l'archive du dossier, et un NAM de plus dans un fichier téléchargé est un risque
     * de plus.
     */
    public record UsagerExporte(IdentifiantUsager identifiant, String nom, String prenom, LocalDate dateDeNaissance) {

        public UsagerExporte {
            if (identifiant == null || nom == null || nom.isBlank() || prenom == null || prenom.isBlank()
                    || dateDeNaissance == null) {
                throw new RegleMetierViolee("refus.domaine.chronologie.export-nomme-usager-identifiant-nom-prenom-date",
                        "L'export nomme l'usager : identifiant, nom, prénom et date de naissance.");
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
                throw new RegleMetierViolee("refus.domaine.chronologie.export-porte-usager-etablissement-auteur-date",
                        "L'export porte l'usager, l'établissement, son auteur et sa date.");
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

    /** Lit le contenu en clair d'une pièce, sous les droits de l'export qui l'a assemblée. */
    @FunctionalInterface
    public interface LecteurDesContenus {
        byte[] contenu(PieceDuDossier piece);
    }

    /**
     * Les pièces jointes du dossier exporté. Leurs contenus sont joints à l'archive, ou portés ailleurs — le paquet de
     * l'établissement les range une fois pour tous les dossiers (ADR-0113) : le dossier les désigne alors sans les lire.
     */
    public static final class PiecesJointes {

        private final List<PieceDuDossier> pieces;
        private final Map<UUID, LecteurDesContenus> lecteurs;
        private final boolean contenusJoints;

        private PiecesJointes(List<PieceDuDossier> pieces, Map<UUID, LecteurDesContenus> lecteurs,
                              boolean contenusJoints) {
            this.pieces = List.copyOf(pieces);
            this.lecteurs = Map.copyOf(lecteurs);
            this.contenusJoints = contenusJoints;
        }

        /** De la plus anciennement déposée à la plus récente, retirées comprises. */
        public List<PieceDuDossier> pieces() {
            return pieces;
        }

        /** Vrai si l'archive porte les contenus; faux s'ils sont portés par un autre fichier du paquet. */
        public boolean contenusJoints() {
            return contenusJoints;
        }

        /** Les pièces dont l'archive porte le contenu : toutes celles qui n'ont pas été retirées. */
        public List<PieceDuDossier> livrees() {
            return contenusJoints ? pieces.stream().filter(PieceDuDossier::contenuExporte).toList() : List.of();
        }

        /**
         * Le contenu d'une pièce livrée, lu à l'instant : le producteur l'écrit puis l'oublie avant la suivante.
         *
         * @throws RegleMetierViolee si la pièce n'est pas livrée par cette archive
         */
        public byte[] contenu(PieceDuDossier piece) {
            if (!contenusJoints || piece == null || piece.estRetiree() || !lecteurs.containsKey(piece.identifiant())) {
                throw new RegleMetierViolee("refus.domaine.chronologie.piece-non-livree",
                        "Cette pièce jointe n'est pas livrée par l'archive du dossier.");
            }
            return lecteurs.get(piece.identifiant()).contenu(piece);
        }
    }

    private DossierExporte(EnTete entete, List<RubriqueExportee> incluses, List<RubriqueExclue> exclues,
                           PiecesJointes piecesJointes, MentionDArchivage archivage) {
        this.entete = entete;
        this.incluses = List.copyOf(incluses);
        this.exclues = List.copyOf(exclues);
        this.piecesJointes = piecesJointes;
        this.archivage = archivage;
    }

    public static Assemblage assembler(EnTete entete) {
        if (entete == null) {
            throw new RegleMetierViolee("refus.domaine.chronologie.export-porte-tete", "L'export porte son en-tête.");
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

    /** Les pièces jointes, si elles ont été lues; sinon, elles figurent parmi les exclusions. */
    public Optional<PiecesJointes> piecesJointes() {
        return Optional.ofNullable(piecesJointes);
    }

    /** La durée et le lieu de conservation de l'archive, pour un paquet d'archive seulement (ADR-0138). */
    public Optional<MentionDArchivage> archivage() {
        return Optional.ofNullable(archivage);
    }

    /** Ce que les sources ont rendu, rubrique par rubrique, et ce qu'elles n'ont pas pu rendre. */
    public static final class Assemblage {

        private final EnTete entete;
        private final Map<RubriqueDuDossier, List<ElementDeChronologie>> elements =
                new EnumMap<>(RubriqueDuDossier.class);
        private final Map<RubriqueDuDossier, List<ModificationDuDossier>> modifications =
                new EnumMap<>(RubriqueDuDossier.class);
        private final Map<RubriqueDuDossier, RaisonDExclusion> exclusions = new EnumMap<>(RubriqueDuDossier.class);
        private final Map<UUID, PieceDuDossier> pieces = new LinkedHashMap<>();
        private final Map<UUID, LecteurDesContenus> lecteurs = new LinkedHashMap<>();
        private boolean piecesTenues;
        private boolean contenusAilleurs;
        private RaisonDExclusion exclusionDesPieces;
        private MentionDArchivage archivage;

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
                throw new RegleMetierViolee("refus.domaine.chronologie.rubrique-exclue-export-raison",
                        "Une rubrique exclue de l'export l'est pour une raison.");
            }
            rubriques.forEach(rubrique -> exclusions.putIfAbsent(rubrique, raison));
            return this;
        }

        /** Ce qu'une source des pièces jointes a rendu, et de quoi lire chaque contenu; même vide, elle est lue. */
        public Assemblage piecesLues(List<PieceDuDossier> lues, LecteurDesContenus lecteur) {
            if (lecteur == null) {
                throw new RegleMetierViolee("refus.domaine.chronologie.pieces-sans-lecteur",
                        "Les pièces jointes lues viennent avec de quoi lire leur contenu.");
            }
            piecesTenues = true;
            lues.forEach(piece -> {
                pieces.putIfAbsent(piece.identifiant(), piece);
                lecteurs.putIfAbsent(piece.identifiant(), lecteur);
            });
            return this;
        }

        /** Les pièces ne sont pas lues, et pourquoi; la première raison l'emporte, comme pour les rubriques. */
        public Assemblage piecesExclues(RaisonDExclusion raison) {
            if (raison == null) {
                throw new RegleMetierViolee("refus.domaine.chronologie.pieces-sans-raison",
                        "Des pièces jointes exclues de l'export le sont pour une raison.");
            }
            exclusionDesPieces = exclusionDesPieces == null ? raison : exclusionDesPieces;
            return this;
        }

        /** Les contenus sont portés par un autre fichier du paquet : le dossier désigne les pièces sans les lire. */
        public Assemblage contenusDesPiecesAilleurs() {
            contenusAilleurs = true;
            return this;
        }

        /** Le dossier est scellé en paquet d'archive : le manifeste dira sa durée et son lieu de conservation. */
        public Assemblage archivage(MentionDArchivage mention) {
            if (mention == null) {
                throw new RegleMetierViolee("refus.domaine.chronologie.archivage-sans-mention",
                        "Un paquet d'archive dit sa durée et son lieu de conservation.");
            }
            archivage = mention;
            return this;
        }

        public DossierExporte dossier() {
            List<RubriqueExportee> incluses = Arrays.stream(RubriqueDuDossier.values())
                    .filter(rubrique -> !exclusions.containsKey(rubrique))
                    .filter(rubrique -> elements.containsKey(rubrique) || modifications.containsKey(rubrique))
                    .map(this::exportee).toList();
            List<RubriqueExclue> exclues = new ArrayList<>(exclusions.entrySet().stream()
                    .map(exclusion -> RubriqueExclue.de(exclusion.getKey(), exclusion.getValue())).toList());
            if (exclusionDesPieces != null || !piecesTenues) {
                exclues.add(RubriqueExclue.piecesJointes(exclusionDesPieces == null ? RaisonDExclusion.NON_TENUE
                        : exclusionDesPieces));
                return new DossierExporte(entete, incluses, exclues, null, archivage);
            }
            List<PieceDuDossier> ordonnees = pieces.values().stream().sorted(Comparator
                    .comparing((PieceDuDossier piece) -> piece.depot().le())
                    .thenComparing(PieceDuDossier::identifiant)).toList();
            return new DossierExporte(entete, incluses, exclues,
                    new PiecesJointes(ordonnees, lecteurs, !contenusAilleurs), archivage);
        }

        private RubriqueExportee exportee(RubriqueDuDossier rubrique) {
            return new RubriqueExportee(rubrique,
                    ChronologieDuDossier.reunir(elements.getOrDefault(rubrique, List.of())).elements().reversed(),
                    HistoriqueDuDossier.reunir(modifications.getOrDefault(rubrique, List.of())).modifications()
                            .reversed());
        }
    }
}
