package ca.vinaitsolution.telesoin.domain.conservation;

import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.ICI;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.MAINTENANT;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.consignation;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.dossier;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.termes;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 3.7 (ADR-0138) — la règle fixée d'une catégorie de pièce jointe l'emporte sur celle du dossier : une pièce
 * que sa catégorie conserve encore retient la destruction du dossier qui l'emporterait.
 */
@DisplayName("Conservation par catégorie de pièce jointe, l'emportant sur le dossier (critère 3.7, ADR-0138)")
class ConservationParCategorieDePieceTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 19);
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final Instant INSCRITE = Instant.parse("2015-01-10T12:00:00Z");
    private static final IdentifiantValeur PHOTO = new IdentifiantValeur(UUID.randomUUID());

    private final List<RegleDeConservation> regles = new ArrayList<>();
    private final List<GelDeConservation> gels = new ArrayList<>();
    private final List<FaitsDUnePiece> pieces = new ArrayList<>();
    private final List<CategorieDeConservation> categories = new ArrayList<>(List.of(dossier()));
    private final UUID rita = UUID.randomUUID();
    private final UUID louise = UUID.randomUUID();
    private Set<UUID> archives = Set.of();

    private final CategorieDeConservation photos = new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()),
            "Photos cliniques", true, Optional.of(ObjetConserve.PIECES_JOINTES), Optional.of("PHOTO_CLINIQUE"));

    ConservationParCategorieDePieceTest() {
        regle(dossier(), DureeDeConservation.enMois(24), PointDeDepart.INSCRIPTION, ActionALEcheance.DETRUIRE);
    }

    private void regle(CategorieDeConservation categorie, DureeDeConservation duree, PointDeDepart depart,
                       ActionALEcheance action) {
        regles.add(new CalendrierDeConservation(regles).consigner(categorie, new TermesDeLaRegle(duree, depart,
                LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-12", action), consignation("admin.a")));
    }

    private void photos(DureeDeConservation duree) {
        categories.add(photos);
        regle(photos, duree, PointDeDepart.DATE_DU_DEPOT, ActionALEcheance.DETRUIRE);
    }

    private void piece(UUID usager, String code, LocalDate depot) {
        pieces.add(new FaitsDUnePiece(UUID.randomUUID(), usager, PHOTO, code,
                depot.atTime(12, 0).atZone(ZONE).toInstant()));
    }

    private Reperage reperer() {
        return RepereurDEcheances.reperer(new SituationDeLaConservation(new CalendrierDeConservation(regles), categories,
                gels, List.of(new FaitsDeLUsager(rita, INSCRITE, INSCRITE, Optional.empty()),
                new FaitsDeLUsager(louise, INSCRITE, INSCRITE, Optional.empty())), pieces, AUJOURDHUI, ZONE,
                archives));
    }

    @Test
    @DisplayName("CE-01 : défaut — sans règle par catégorie, les pièces suivent le dossier, détruit à son échéance")
    void parDefaut() {
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2026, 10, 1));

        Reperage reperage = reperer();

        assertThat(reperage.dossierEchu(rita)).isTrue();
        assertThat(reperage.dossierEchu(louise)).isTrue();
        assertThat(reperage.raisons()).noneMatch(raison -> raison.contains("pièces jointes (catégorie"));
    }

    @Test
    @DisplayName("CE-02 : une pièce que la règle de sa catégorie conserve encore retient le dossier entier")
    void pieceConserveeRetient() {
        photos(DureeDeConservation.enMois(120));
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2022, 3, 1));

        Reperage reperage = reperer();

        assertThat(reperage.dossierEchu(rita)).as("sa photo se conserve jusqu'en 2032").isFalse();
        assertThat(reperage.dossierEchu(louise)).as("aucune pièce : son dossier suit sa règle").isTrue();
        assertThat(reperage.pieces()).isEmpty();
        assertThat(reperage.raisons()).contains("1 dossier(s) échu(s) retenu(s) par leurs pièces jointes (catégorie(s) "
                + "« PHOTO_CLINIQUE ») : la règle de la catégorie l'emporte sur celle du dossier.");
    }

    @Test
    @DisplayName("CE-03 : une pièce échue à sa catégorie ne retient rien; elle s'épure seule (ADR-0091)")
    void pieceEchueNeRetientPas() {
        photos(DureeDeConservation.enMois(12));
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2024, 1, 1));

        Reperage reperage = reperer();

        assertThat(reperage.dossierEchu(rita)).isTrue();
        assertThat(reperage.pieces()).singleElement().satisfies(element ->
                assertThat(element.usager()).contains(rita));
    }

    @Test
    @DisplayName("CE-04 : une règle plus courte que le dossier retient encore une pièce déposée trop récemment")
    void reglePlusCourteMaisPieceRecente() {
        photos(DureeDeConservation.enMois(6));
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2026, 9, 1));

        assertThat(reperer().dossierEchu(rita)).as("la photo de septembre se conserve six mois").isFalse();
    }

    @Test
    @DisplayName("CE-05 : une conservation permanente de la catégorie retient le dossier pour toujours")
    void permanente() {
        photos(DureeDeConservation.conservationPermanente());
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2015, 2, 1));

        assertThat(reperer().dossierEchu(rita)).isFalse();
    }

    @Test
    @DisplayName("CE-06 : une règle à fixer n'est pas fixée : elle ne retient rien, comme avant")
    void aFixer() {
        photos(DureeDeConservation.aFixer());
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2026, 10, 1));

        assertThat(reperer().dossierEchu(rita)).isTrue();
    }

    @Test
    @DisplayName("CE-07 : le gel d'une catégorie de pièces retient le dossier de ceux qui en portent, même à fixer")
    void gelDeLaCategorie() {
        photos(DureeDeConservation.aFixer());
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2015, 2, 1));
        gels.add(GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, photos.id(),
                new ActeDeGel("Litige", "Contentieux", "admin.a", MAINTENANT)));

        Reperage reperage = reperer();

        assertThat(reperage.dossierEchu(rita)).isFalse();
        assertThat(reperage.dossierEchu(louise)).isTrue();
    }

    @Test
    @DisplayName("CE-08 : la plus longue des règles qui désignent la catégorie l'emporte")
    void plusLongue() {
        photos(DureeDeConservation.enMois(12));
        CategorieDeConservation longue = new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()),
                "Photos — médico-légal", true, Optional.of(ObjetConserve.PIECES_JOINTES), Optional.of("PHOTO_CLINIQUE"));
        categories.add(longue);
        regle(longue, DureeDeConservation.enMois(240), PointDeDepart.DATE_DU_DEPOT, ActionALEcheance.DETRUIRE);
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2016, 1, 1));

        assertThat(reperer().dossierEchu(rita)).isFalse();
    }

    @Test
    @DisplayName("CE-08 bis : une catégorie permanente retient, quelle que soit la durée d'une autre qui la désigne")
    void permanenteEtEnMois() {
        photos(DureeDeConservation.conservationPermanente());
        CategorieDeConservation courte = new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()),
                "Photos — courte", true, Optional.of(ObjetConserve.PIECES_JOINTES), Optional.of("PHOTO_CLINIQUE"));
        categories.add(courte);
        regle(courte, DureeDeConservation.enMois(1), PointDeDepart.DATE_DU_DEPOT, ActionALEcheance.DETRUIRE);
        gels.add(GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, courte.id(),
                new ActeDeGel("Litige", "Contentieux", "admin.a", MAINTENANT)));
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2015, 2, 1));

        assertThat(reperer().dossierEchu(rita)).isFalse();
    }

    @Test
    @DisplayName("CE-09 : une pièce d'une catégorie qu'aucune règle ne désigne, ou d'un autre usager, ne retient rien")
    void autresPieces() {
        photos(DureeDeConservation.enMois(120));
        piece(louise, "LETTRE", LocalDate.of(2026, 1, 1));
        piece(louise, "PHOTO_CLINIQUE", LocalDate.of(2010, 1, 1));
        categories.add(new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()), "Lettres (retirée)", false,
                Optional.of(ObjetConserve.PIECES_JOINTES), Optional.of("LETTRE")));

        Reperage reperage = reperer();

        assertThat(reperage.dossierEchu(rita)).isTrue();
        assertThat(reperage.dossierEchu(louise)).isTrue();
    }

    @Test
    @DisplayName("CE-10 : l'archivage n'est pas retenu : le paquet emporte les pièces, rien n'est effacé")
    void archivage() {
        regles.clear();
        regle(dossier(), DureeDeConservation.enMois(24), PointDeDepart.INSCRIPTION, ActionALEcheance.ARCHIVER);
        photos(DureeDeConservation.conservationPermanente());
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2026, 10, 1));
        archives = Set.of(louise);

        Reperage reperage = reperer();

        assertThat(reperage.dossierEchu(rita, ActionALEcheance.ARCHIVER)).isTrue();
        assertThat(reperage.dossierEchu(louise, ActionALEcheance.ARCHIVER)).isFalse();
        assertThat(reperage.raisons()).contains("1 dossier(s) échu(s) déjà archivé(s) : en conservation semi-active.");
    }

    @Test
    @DisplayName("CE-11 : le gel de l'usager reste la première retenue, avant ses pièces")
    void gelDeLUsager() {
        photos(DureeDeConservation.enMois(120));
        piece(rita, "PHOTO_CLINIQUE", LocalDate.of(2022, 3, 1));
        gels.add(GelDeConservation.surLUsager(UUID.randomUUID(), ICI, rita,
                new ActeDeGel("Plainte", "Commissaire aux plaintes", "admin.a", MAINTENANT)));

        Reperage reperage = reperer();

        assertThat(reperage.dossierEchu(rita)).isFalse();
        assertThat(reperage.raisons()).contains("1 dossier(s) échu(s) retenu(s) par un gel.")
                .noneMatch(raison -> raison.contains("pièces jointes (catégorie"));
    }
}
