package ca.vinaitsolution.telesoin.domain.conservation;

import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.ICI;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.MAINTENANT;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.consignation;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.dossier;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.termes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Devis 16.19 (ADR-0091) — les pièces jointes d'une catégorie documentaire, épurées à l'intérieur du dossier. */
@DisplayName("Épuration des pièces jointes par catégorie documentaire (ADR-0091)")
class EpurationDesPiecesTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 19);
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final IdentifiantValeur PHOTO = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur LETTRE = new IdentifiantValeur(UUID.randomUUID());

    private static CategorieDeConservation photos(String libelle, String code) {
        return new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()), libelle, true,
                Optional.of(ObjetConserve.PIECES_JOINTES), Optional.ofNullable(code));
    }

    private final List<RegleDeConservation> regles = new ArrayList<>();
    private final List<GelDeConservation> gels = new ArrayList<>();
    private final List<FaitsDUnePiece> pieces = new ArrayList<>();
    private final List<CategorieDeConservation> categories = new ArrayList<>();

    private void regle(CategorieDeConservation categorie, DureeDeConservation duree) {
        regles.add(new CalendrierDeConservation(regles).consigner(categorie,
                termes(duree, PointDeDepart.DATE_DU_DEPOT, LocalDate.of(2020, 1, 1)), consignation("admin.a")));
    }

    private UUID piece(UUID usager, IdentifiantValeur categorie, String code, LocalDate depot) {
        UUID piece = UUID.randomUUID();
        pieces.add(new FaitsDUnePiece(piece, usager, categorie, code, depot.atTime(12, 0).atZone(ZONE).toInstant()));
        return piece;
    }

    private Reperage reperer() {
        return RepereurDEcheances.reperer(new SituationDeLaConservation(new CalendrierDeConservation(regles), categories,
                gels, List.of(), pieces, AUJOURDHUI, ZONE));
    }

    @Nested
    @DisplayName("Catégorie de conservation des pièces")
    class Categorie {

        private ValeurDeReferentiel valeur(Map<String, String> attributs) {
            return new ValeurDeReferentiel(PHOTO, ICI, CategorieDeConservation.REFERENTIEL, "PHOTOS",
                    new Libelles("Photos cliniques", "Clinical photos"), 0, true, null, new TreeMap<>(attributs), null);
        }

        @Test
        @DisplayName("l'attribut categorieDePieceJointe désigne, par son code, la catégorie documentaire gouvernée")
        void lue() {
            CategorieDeConservation lue = CategorieDeConservation.depuis(valeur(Map.of(
                    CategorieDeConservation.ATTRIBUT_OBJET, "PIECES_JOINTES",
                    CategorieDeConservation.ATTRIBUT_CATEGORIE_DE_PIECE, "  PHOTO_CLINIQUE ")));
            assertThat(lue.categorieDePiece()).contains("PHOTO_CLINIQUE");
            assertThat(lue.gouverneLesPieces("PHOTO_CLINIQUE")).isTrue();
            assertThat(lue.gouverneLesPieces("LETTRE")).isFalse();
            assertThat(CategorieDeConservation.depuis(valeur(Map.of(CategorieDeConservation.ATTRIBUT_OBJET,
                    "PIECES_JOINTES", CategorieDeConservation.ATTRIBUT_CATEGORIE_DE_PIECE, " "))).categorieDePiece())
                    .isEmpty();
            assertThat(CategorieDeConservation.choixDObjet()).contains("PIECES_JOINTES");
        }

        @Test
        @DisplayName("seule une catégorie active, d'objet « pièces jointes », gouverne des pièces")
        void gouverne() {
            assertThat(new CategorieDeConservation(PHOTO, "Photos", false, Optional.of(ObjetConserve.PIECES_JOINTES),
                    Optional.of("PHOTO_CLINIQUE")).gouverneLesPieces("PHOTO_CLINIQUE")).isFalse();
            assertThat(new CategorieDeConservation(PHOTO, "Dossier", true, Optional.of(ObjetConserve.DOSSIER_DE_L_USAGER),
                    Optional.of("PHOTO_CLINIQUE")).gouverneLesPieces("PHOTO_CLINIQUE")).isFalse();
            assertThat(new CategorieDeConservation(PHOTO, "Photos", true, Optional.of(ObjetConserve.PIECES_JOINTES),
                    null).categorieDePiece()).isEmpty();
            assertThat(dossier().categorieDePiece()).isEmpty();
        }

        @Test
        @DisplayName("une règle des pièces part du dépôt de la pièce, et de rien d'autre")
        void pointDeDepart() {
            CategorieDeConservation photos = photos("Photos", "PHOTO_CLINIQUE");
            assertThat(new CalendrierDeConservation(List.of()).consigner(photos, termes(DureeDeConservation.enMois(6),
                    PointDeDepart.DATE_DU_DEPOT, AUJOURDHUI), consignation("admin.a")).version()).isEqualTo(1);
            assertThatThrownBy(() -> new CalendrierDeConservation(List.of()).consigner(photos,
                    termes(DureeDeConservation.enMois(6), PointDeDepart.INSCRIPTION, AUJOURDHUI), consignation("admin.a")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne se date pas");
            assertThat(new FaitsDeLUsager(UUID.randomUUID(), MAINTENANT, MAINTENANT, Optional.empty())
                    .depart(PointDeDepart.DATE_DU_DEPOT, ZONE)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Repérage")
    class Reperer {

        @Test
        @DisplayName("CE-01 : sans catégorie des pièces, aucune pièce n'est proposée, et rien n'est dit de plus")
        void sansCategorie() {
            piece(UUID.randomUUID(), PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2000, 1, 1));
            categories.add(dossier());
            Reperage reperage = reperer();
            assertThat(reperage.pieces()).isEmpty();
            assertThat(reperage.raisons()).noneMatch(raison -> raison.contains("pièce"));
        }

        @Test
        @DisplayName("CE-02 : une catégorie qui ne désigne aucune catégorie documentaire n'épure rien, et le dit")
        void sansCode() {
            categories.add(photos("Photos", null));
            assertThat(reperer().raisons()).contains("« Photos » ne désigne aucune catégorie de pièce jointe : rien "
                    + "n'en est épuré.");
        }

        @Test
        @DisplayName("CE-03 : à fixer, rien n'est proposé")
        void aFixer() {
            categories.add(photos("Photos", "PHOTO_CLINIQUE"));
            piece(UUID.randomUUID(), PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2000, 1, 1));
            Reperage reperage = reperer();
            assertThat(reperage.pieces()).isEmpty();
            assertThat(reperage.raisons()).anyMatch(raison -> raison.contains("À fixer par l'établissement"));
        }

        @Test
        @DisplayName("CE-04 : les pièces déposées avant le seuil, par usager; ni les récentes ni celles d'une autre catégorie")
        void echues() {
            CategorieDeConservation photos = photos("Photos", "PHOTO_CLINIQUE");
            categories.add(photos);
            regle(photos, DureeDeConservation.enMois(24));
            UUID louise = UUID.randomUUID();
            UUID marc = UUID.randomUUID();
            piece(louise, PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2024, 11, 18));
            piece(louise, PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2023, 1, 1));
            piece(louise, PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2024, 11, 19));
            piece(louise, LETTRE, "LETTRE", LocalDate.of(2000, 1, 1));
            piece(marc, PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2020, 1, 1));

            Reperage reperage = reperer();

            assertThat(reperage.pieces()).hasSize(2);
            ElementDEpuration deLouise = reperage.piecesEchues(louise, PHOTO).orElseThrow();
            assertThat(deLouise.volume()).as("le jour même du seuil n'est pas échu").isEqualTo(2);
            assertThat(deLouise.echeance()).isEqualTo(LocalDate.of(2024, 11, 19));
            assertThat(deLouise.fondement()).startsWith("Catégorie de pièce jointe « PHOTO_CLINIQUE » — version 1");
            assertThat(reperage.piecesEchues(marc, PHOTO).orElseThrow().volume()).isEqualTo(1);
            assertThat(reperage.piecesEchues(louise, LETTRE)).isEmpty();
            assertThat(reperage.dossierEchu(louise)).as("le dossier, lui, n'est pas échu").isFalse();
        }

        @Test
        @DisplayName("CE-05 : la plus longue des règles qui désignent la même catégorie documentaire l'emporte")
        void plusLongue() {
            CategorieDeConservation courte = photos("Photos (courte)", "PHOTO_CLINIQUE");
            CategorieDeConservation longue = photos("Photos (longue)", "PHOTO_CLINIQUE");
            categories.addAll(List.of(courte, longue));
            regle(courte, DureeDeConservation.enMois(12));
            regle(longue, DureeDeConservation.enMois(60));
            piece(UUID.randomUUID(), PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2023, 1, 1));
            assertThat(reperer().pieces()).isEmpty();
        }

        @Test
        @DisplayName("CE-06 : le gel d'un usager retient ses pièces; celui de la catégorie, toutes")
        void gels() {
            CategorieDeConservation photos = photos("Photos", "PHOTO_CLINIQUE");
            categories.add(photos);
            regle(photos, DureeDeConservation.enMois(12));
            UUID louise = UUID.randomUUID();
            UUID marc = UUID.randomUUID();
            piece(louise, PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2020, 1, 1));
            piece(louise, PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2021, 1, 1));
            piece(marc, PHOTO, "PHOTO_CLINIQUE", LocalDate.of(2020, 1, 1));
            gels.add(GelDeConservation.surLUsager(UUID.randomUUID(), ICI, louise,
                    new ActeDeGel("Plainte", "Commissaire aux plaintes", "admin.a", MAINTENANT)));

            Reperage reperage = reperer();
            assertThat(reperage.piecesEchues(louise, PHOTO)).isEmpty();
            assertThat(reperage.piecesEchues(marc, PHOTO)).isPresent();
            assertThat(reperage.raisons()).contains(
                    "2 pièce(s) jointe(s) échue(s) de la catégorie « PHOTO_CLINIQUE » retenue(s) par un gel.");

            gels.add(GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, photos.id(),
                    new ActeDeGel("Litige", "Contentieux", "admin.a", MAINTENANT)));
            assertThat(reperer().pieces()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Éléments, approbation et rapport")
    class Elements {

        @Test
        @DisplayName("les pièces nomment l'usager et la catégorie; le dossier et le journal, jamais la catégorie")
        void element() {
            UUID usager = UUID.randomUUID();
            ElementDEpuration element = ElementDEpuration.pieces(usager, PHOTO, AUJOURDHUI, 3, "version 1");
            assertThat(element.viseLesPieces(usager, PHOTO)).isTrue();
            assertThat(element.viseLesPieces(usager, LETTRE)).isFalse();
            assertThat(element.viseLesPieces(UUID.randomUUID(), PHOTO)).isFalse();
            assertThat(ElementDEpuration.dossier(usager, AUJOURDHUI, "v").viseLesPieces(usager, PHOTO)).isFalse();
            assertThatThrownBy(() -> ElementDEpuration.pieces(usager, null, AUJOURDHUI, 3, "v"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("catégorie documentaire");
            assertThatThrownBy(() -> ElementDEpuration.pieces(null, PHOTO, AUJOURDHUI, 3, "v"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDEpuration(ObjetConserve.DOSSIER_DE_L_USAGER, Optional.of(usager),
                    AUJOURDHUI, 1, "v", Optional.of(PHOTO))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDEpuration(ObjetConserve.DOSSIER_DE_L_USAGER, Optional.of(usager),
                    AUJOURDHUI, 1, "v", null)).isInstanceOf(RegleMetierViolee.class);
            assertThat(new Reperage(List.of(), Optional.empty(), List.of()).pieces()).isEmpty();
        }

        @Test
        @DisplayName("une approbation des pièces n'ouvre pas le dossier entier, ni l'inverse")
        void approbation() {
            UUID louise = UUID.randomUUID();
            UUID marc = UUID.randomUUID();
            EpurationApprouvee approuvee = PropositionDEpuration.proposer(consignation("ordonnanceur"), List.of(
                    ElementDEpuration.pieces(louise, PHOTO, AUJOURDHUI, 2, "v"),
                    ElementDEpuration.dossier(marc, AUJOURDHUI, "v"))).approuver("admin.b", MAINTENANT, Optional.empty());
            assertThat(approuvee.viseDesPieces(louise)).isTrue();
            assertThat(approuvee.vise(louise)).isFalse();
            assertThat(approuvee.vise(marc)).isTrue();
            assertThat(approuvee.viseDesPieces(marc)).isFalse();
        }

        @Test
        @DisplayName("le rapport nomme chaque pièce effacée; un élément épargné n'en nomme aucune")
        void rapport() {
            UUID piece = UUID.randomUUID();
            UUID instruction = UUID.randomUUID();
            RapportDEpuration.Resultat effacees = RapportDEpuration.Resultat.piecesEffacees(1, "2 pièces", instruction,
                    4, List.of(piece));
            assertThat(effacees.issue()).isEqualTo(IssueDeLEpuration.DETRUIT);
            assertThat(effacees.effaces()).containsExactly(piece);
            assertThat(effacees.instruction()).contains(instruction);
            assertThat(RapportDEpuration.Resultat.epargne(2, "gel").effaces()).isEmpty();
            assertThatThrownBy(() -> new RapportDEpuration.Resultat(1, IssueDeLEpuration.EPARGNE, "gel", Optional.empty(),
                    Optional.empty(), List.of(piece))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Seul un élément détruit");
            assertThatThrownBy(() -> new RapportDEpuration.Resultat(1, IssueDeLEpuration.DETRUIT, "fait",
                    Optional.empty(), Optional.of(1L), null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les faits d'une pièce portent tout ce qu'il faut, et se datent au fuseau de l'établissement")
        void faits() {
            Instant tard = LocalDate.of(2026, 1, 1).atTime(23, 30).atZone(ZONE).toInstant();
            FaitsDUnePiece piece = new FaitsDUnePiece(UUID.randomUUID(), UUID.randomUUID(), PHOTO, "PHOTO_CLINIQUE", tard);
            assertThat(piece.deposeeAvant(LocalDate.of(2026, 1, 2), ZONE)).isTrue();
            assertThat(piece.deposeeAvant(LocalDate.of(2026, 1, 1), ZONE)).isFalse();
            assertThatThrownBy(() -> new FaitsDUnePiece(null, UUID.randomUUID(), PHOTO, "P", tard))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FaitsDUnePiece(UUID.randomUUID(), null, PHOTO, "P", tard))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FaitsDUnePiece(UUID.randomUUID(), UUID.randomUUID(), null, "P", tard))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FaitsDUnePiece(UUID.randomUUID(), UUID.randomUUID(), PHOTO, null, tard))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FaitsDUnePiece(UUID.randomUUID(), UUID.randomUUID(), PHOTO, "P", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SituationDeLaConservation(new CalendrierDeConservation(List.of()), List.of(),
                    List.of(), List.of(), null, AUJOURDHUI, ZONE)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
