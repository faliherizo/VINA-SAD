package ca.vinaitsolution.telesoin.domain.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("Graphiques et tableaux de bord sur les vues analytiques (critère 11.3, ADR-0139)")
class GraphiquesEtTableauxDeBordTest {

    private static final ColonneAnalytique ETAT = new ColonneAnalytique("etat", NatureDeColonne.TEXTE, "État");
    private static final ColonneAnalytique HEURES = new ColonneAnalytique("heures", NatureDeColonne.NOMBRE, "Délai");
    private static final ColonneAnalytique RECUE = new ColonneAnalytique("recue_a", NatureDeColonne.INSTANT, "Reçue");
    private static final ColonneAnalytique JOUR = new ColonneAnalytique("jour", NatureDeColonne.DATE, "Jour");
    private static final ColonneAnalytique ANNULEE = new ColonneAnalytique("annulee", NatureDeColonne.BOOLEEN, "Annulée");
    private static final VueAnalytique DEMANDES = new VueAnalytique("demandes", "Demandes",
            List.of(ETAT, HEURES, RECUE, JOUR, ANNULEE));
    private static final CatalogueAnalytique CATALOGUE = new CatalogueAnalytique(List.of(DEMANDES));
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-11-26T14:00:00Z");

    private static DefinitionDeGraphique barresParEtat() {
        return new DefinitionDeGraphique("demandes", TypeDeGraphique.BARRES, MesureDeGraphique.compte(),
                RegroupementDeGraphique.parValeur("etat"), List.of());
    }

    private static DefinitionDeGraphique graphique(TypeDeGraphique type, MesureDeGraphique mesure,
                                                   RegroupementDeGraphique regroupement) {
        return new DefinitionDeGraphique("demandes", type, mesure, regroupement, List.of());
    }

    private static PointDeGraphique point(String etiquette, long valeur) {
        return PointDeGraphique.de(new Cellule.Texte(etiquette), BigDecimal.valueOf(valeur));
    }

    private static List<PointDeGraphique> points(int nombre) {
        return IntStream.rangeClosed(1, nombre).mapToObj(rang -> point("g" + rang, rang)).toList();
    }

    @Nested
    @DisplayName("Forme d'un graphique")
    class Forme {

        @Test
        @DisplayName("les types, agrégats et granularités disent ce qu'ils exigent")
        void listesCodees() {
            assertThat(TypeDeGraphique.BARRES.pointsAuPlus()).isEqualTo(50);
            assertThat(TypeDeGraphique.LIGNES.pointsAuPlus()).isEqualTo(400);
            assertThat(TypeDeGraphique.ANNEAU.pointsAuPlus()).isEqualTo(DonneesDeGraphique.PARTS_AU_PLUS);
            assertThat(TypeDeGraphique.INDICATEUR.pointsAuPlus()).isEqualTo(1);
            assertThat(TypeDeGraphique.INDICATEUR.regroupe()).isFalse();
            assertThat(TypeDeGraphique.ANNEAU.regroupe()).isTrue();
            assertThat(AgregatDeMesure.COMPTE.porteSurUneColonne()).isFalse();
            assertThat(AgregatDeMesure.MOYENNE.porteSurUneColonne()).isTrue();
            assertThat(AgregatDeMesure.SOMME.seCumule()).isTrue();
            assertThat(AgregatDeMesure.MAXIMUM.seCumule()).isFalse();
            assertThat(GranulariteDeRegroupement.VALEUR.estCalendaire()).isFalse();
            assertThat(GranulariteDeRegroupement.MOIS.estCalendaire()).isTrue();
        }

        @Test
        @DisplayName("une mesure compte les lignes sans colonne, ou agrège une colonne nommée")
        void mesure() {
            assertThat(MesureDeGraphique.compte().colonneMesuree()).isEmpty();
            assertThat(new MesureDeGraphique(AgregatDeMesure.COMPTE, "  ").colonneMesuree()).isEmpty();
            assertThat(new MesureDeGraphique(AgregatDeMesure.SOMME, " heures ").colonneMesuree()).contains("heures");
            assertThatThrownBy(() -> new MesureDeGraphique(null, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Choisissez ce que le graphique mesure.");
            assertThatThrownBy(() -> new MesureDeGraphique(AgregatDeMesure.MOYENNE, null))
                    .hasMessageContaining("colonne numérique");
            assertThatThrownBy(() -> new MesureDeGraphique(AgregatDeMesure.COMPTE, "heures"))
                    .hasMessageContaining("aucune colonne");
        }

        @Test
        @DisplayName("un regroupement nomme sa colonne; sans granularité, il regroupe par valeur")
        void regroupement() {
            assertThat(new RegroupementDeGraphique(" etat ", null))
                    .isEqualTo(new RegroupementDeGraphique("etat", GranulariteDeRegroupement.VALEUR));
            assertThatThrownBy(() -> new RegroupementDeGraphique(" ", null)).hasMessageContaining("nomme sa colonne");
            assertThatThrownBy(() -> new RegroupementDeGraphique(null, null)).hasMessageContaining("nomme sa colonne");
        }

        @Test
        @DisplayName("un graphique désigne sa vue, son type et sa mesure; ses filtres sont bornés")
        void definition() {
            DefinitionDeGraphique definition = new DefinitionDeGraphique(" demandes ", TypeDeGraphique.BARRES,
                    MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("etat"), null);
            assertThat(definition.vue()).isEqualTo("demandes");
            assertThat(definition.filtres()).isEmpty();
            assertThat(definition.regroupementChoisi()).contains(RegroupementDeGraphique.parValeur("etat"));
            assertThatThrownBy(() -> new DefinitionDeGraphique(" ", TypeDeGraphique.BARRES, MesureDeGraphique.compte(),
                    null, null)).hasMessageContaining("désigne une vue");
            assertThatThrownBy(() -> new DefinitionDeGraphique(null, TypeDeGraphique.BARRES,
                    MesureDeGraphique.compte(), null, null)).hasMessageContaining("désigne une vue");
            assertThatThrownBy(() -> graphique(null, MesureDeGraphique.compte(), null))
                    .hasMessageContaining("type de graphique");
            assertThatThrownBy(() -> graphique(TypeDeGraphique.BARRES, null, null))
                    .hasMessageContaining("mesure");
            List<DefinitionDeRapport.Filtre> onze = Collections.nCopies(11,
                    new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.EGAL, "RECUE"));
            assertThatThrownBy(() -> new DefinitionDeGraphique("demandes", TypeDeGraphique.INDICATEUR,
                    MesureDeGraphique.compte(), null, onze)).hasMessageContaining("au plus 10 filtres");
        }

        @ParameterizedTest
        @EnumSource(value = TypeDeGraphique.class, names = {"BARRES", "LIGNES", "ANNEAU"})
        @DisplayName("barres, lignes et anneau regroupent par une colonne")
        void regroupementExige(TypeDeGraphique type) {
            assertThatThrownBy(() -> graphique(type, MesureDeGraphique.compte(), null))
                    .hasMessageContaining("regroupe ses valeurs");
        }

        @Test
        @DisplayName("un indicateur ne regroupe pas; un anneau ne montre que des parts qui s'additionnent")
        void indicateurEtAnneau() {
            assertThat(graphique(TypeDeGraphique.INDICATEUR, MesureDeGraphique.compte(), null).regroupementChoisi())
                    .isEmpty();
            assertThatThrownBy(() -> graphique(TypeDeGraphique.INDICATEUR, MesureDeGraphique.compte(),
                    RegroupementDeGraphique.parValeur("etat"))).hasMessageContaining("retirez le regroupement");
            assertThatThrownBy(() -> graphique(TypeDeGraphique.ANNEAU,
                    new MesureDeGraphique(AgregatDeMesure.MOYENNE, "heures"), RegroupementDeGraphique.parValeur("etat")))
                    .hasMessageContaining("parts d'un tout");
            assertThat(graphique(TypeDeGraphique.ANNEAU, new MesureDeGraphique(AgregatDeMesure.SOMME, "heures"),
                    RegroupementDeGraphique.parValeur("etat")).type()).isEqualTo(TypeDeGraphique.ANNEAU);
        }
    }

    @Nested
    @DisplayName("Vérification contre le catalogue")
    class Verification {

        @Test
        @DisplayName("un graphique valide devient une requête de colonnes du dictionnaire, filtres interprétés")
        void requete() {
            RequeteDeGraphique requete = CATALOGUE.validerGraphique(new DefinitionDeGraphique("demandes",
                    TypeDeGraphique.LIGNES, new MesureDeGraphique(AgregatDeMesure.MOYENNE, "heures"),
                    new RegroupementDeGraphique("recue_a", GranulariteDeRegroupement.MOIS),
                    List.of(new DefinitionDeRapport.Filtre("jour", OperateurDeFiltre.AU_MOINS, "2026-01-01"))));
            assertThat(requete.vue()).isEqualTo(DEMANDES);
            assertThat(requete.agregat()).isEqualTo(AgregatDeMesure.MOYENNE);
            assertThat(requete.colonneMesuree()).contains(HEURES);
            assertThat(requete.colonneRegroupee()).contains(RECUE);
            assertThat(requete.granularite()).isEqualTo(GranulariteDeRegroupement.MOIS);
            assertThat(requete.filtres()).singleElement().satisfies(filtre -> assertThat(filtre.valeur())
                    .isEqualTo(new ValeurDeFiltre.Jour(LocalDate.of(2026, 1, 1))));
            assertThat(requete.lignesALire()).isEqualTo(401);
        }

        @Test
        @DisplayName("un indicateur compte sans colonne ni regroupement, et lit une ligne")
        void indicateur() {
            RequeteDeGraphique requete = CATALOGUE.validerGraphique(graphique(TypeDeGraphique.INDICATEUR,
                    MesureDeGraphique.compte(), null));
            assertThat(requete.colonneMesuree()).isEmpty();
            assertThat(requete.colonneRegroupee()).isEmpty();
            assertThat(requete.granularite()).isEqualTo(GranulariteDeRegroupement.VALEUR);
            assertThat(requete.lignesALire()).isEqualTo(1);
        }

        @Test
        @DisplayName("barres et anneau lisent une ligne de plus que leur plafond, l'anneau tous ses groupes")
        void lignesALire() {
            assertThat(CATALOGUE.validerGraphique(barresParEtat()).lignesALire()).isEqualTo(51);
            assertThat(CATALOGUE.validerGraphique(graphique(TypeDeGraphique.ANNEAU, MesureDeGraphique.compte(),
                    RegroupementDeGraphique.parValeur("annulee"))).lignesALire())
                    .isEqualTo(RequeteDeGraphique.GROUPES_D_UN_ANNEAU_AU_PLUS + 1);
        }

        @Test
        @DisplayName("une vue, une colonne mesurée ou regroupée hors du dictionnaire est refusée")
        void listeBlanche() {
            assertThatThrownBy(() -> CATALOGUE.validerGraphique(new DefinitionDeGraphique("usagers",
                    TypeDeGraphique.INDICATEUR, MesureDeGraphique.compte(), null, List.of())))
                    .hasMessageContaining("Aucune vue analytique « usagers »");
            assertThatThrownBy(() -> CATALOGUE.validerGraphique(graphique(TypeDeGraphique.INDICATEUR,
                    new MesureDeGraphique(AgregatDeMesure.SOMME, "usager_id"), null)))
                    .hasMessageContaining("pas de colonne « usager_id »");
            assertThatThrownBy(() -> CATALOGUE.validerGraphique(graphique(TypeDeGraphique.BARRES,
                    MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("nam"))))
                    .hasMessageContaining("pas de colonne « nam »");
            assertThatThrownBy(() -> CATALOGUE.validerGraphique(new DefinitionDeGraphique("demandes",
                    TypeDeGraphique.INDICATEUR, MesureDeGraphique.compte(), null,
                    List.of(new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.AU_MOINS, "x")))))
                    .hasMessageContaining("ne s'applique pas");
        }

        @Test
        @DisplayName("on ne mesure qu'une colonne numérique")
        void mesureNumerique() {
            assertThatThrownBy(() -> CATALOGUE.validerGraphique(graphique(TypeDeGraphique.INDICATEUR,
                    new MesureDeGraphique(AgregatDeMesure.SOMME, "etat"), null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("La colonne « etat » n'est pas numérique : comptez ses lignes, ou mesurez une autre "
                            + "colonne.");
        }

        @Test
        @DisplayName("un découpage du calendrier exige une colonne datée, une date ou un instant")
        void calendrier() {
            assertThatThrownBy(() -> CATALOGUE.validerGraphique(graphique(TypeDeGraphique.BARRES,
                    MesureDeGraphique.compte(), new RegroupementDeGraphique("etat", GranulariteDeRegroupement.JOUR))))
                    .hasMessage("La colonne « etat » n'est pas datée : regroupez-la par valeur.");
            assertThat(CATALOGUE.validerGraphique(graphique(TypeDeGraphique.BARRES, MesureDeGraphique.compte(),
                    new RegroupementDeGraphique("jour", GranulariteDeRegroupement.ANNEE))).colonneRegroupee())
                    .contains(JOUR);
        }

        @Test
        @DisplayName("une ligne suit un axe ordonné : date, instant ou nombre, jamais un texte ni un booléen")
        void axeOrdonne() {
            assertThatThrownBy(() -> CATALOGUE.validerGraphique(graphique(TypeDeGraphique.LIGNES,
                    MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("etat"))))
                    .hasMessageContaining("axe ordonné");
            assertThatThrownBy(() -> CATALOGUE.validerGraphique(graphique(TypeDeGraphique.LIGNES,
                    MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("annulee"))))
                    .hasMessageContaining("axe ordonné");
            assertThat(CATALOGUE.validerGraphique(graphique(TypeDeGraphique.LIGNES, MesureDeGraphique.compte(),
                    RegroupementDeGraphique.parValeur("heures"))).colonneRegroupee()).contains(HEURES);
            assertThat(CATALOGUE.validerGraphique(graphique(TypeDeGraphique.LIGNES, MesureDeGraphique.compte(),
                    RegroupementDeGraphique.parValeur("jour"))).colonneRegroupee()).contains(JOUR);
        }
    }

    @Nested
    @DisplayName("Points montrés")
    class Points {

        private DonneesDeGraphique composer(TypeDeGraphique type, List<PointDeGraphique> lus) {
            RegroupementDeGraphique regroupement = type.regroupe() ? RegroupementDeGraphique.parValeur("heures") : null;
            return DonneesDeGraphique.composer(CATALOGUE.validerGraphique(graphique(type, MesureDeGraphique.compte(),
                    regroupement)), lus);
        }

        @Test
        @DisplayName("un point a une étiquette, même vide, et une valeur numérique ou vide")
        void formeDUnPoint() {
            assertThat(PointDeGraphique.de(new Cellule.Vide(), null).nombre()).isEmpty();
            assertThat(point("a", 3).nombre()).contains(BigDecimal.valueOf(3));
            assertThat(point("a", 3).autres()).isFalse();
            assertThatThrownBy(() -> PointDeGraphique.de(null, BigDecimal.ONE)).hasMessageContaining("étiquette");
            assertThatThrownBy(() -> new PointDeGraphique(new Cellule.Vide(), new Cellule.Texte("x"), false))
                    .hasMessageContaining("un nombre, ou vide");
            assertThatThrownBy(() -> new PointDeGraphique(new Cellule.Vide(), null, false))
                    .hasMessageContaining("un nombre, ou vide");
        }

        @Test
        @DisplayName("un indicateur montre la valeur lue, ou une valeur vide si rien n'est lu")
        void indicateur() {
            assertThat(composer(TypeDeGraphique.INDICATEUR, List.of(point("", 42))).points())
                    .containsExactly(point("", 42));
            DonneesDeGraphique vide = composer(TypeDeGraphique.INDICATEUR, List.of());
            assertThat(vide.points()).singleElement().satisfies(p -> assertThat(p.nombre()).isEmpty());
            assertThat(vide.tronque()).isFalse();
            assertThat(vide.type()).isEqualTo(TypeDeGraphique.INDICATEUR);
        }

        @Test
        @DisplayName("barres et lignes s'arrêtent à leur plafond, et le disent")
        void plafond() {
            DonneesDeGraphique barres = composer(TypeDeGraphique.BARRES, points(51));
            assertThat(barres.points()).hasSize(50);
            assertThat(barres.tronque()).isTrue();
            DonneesDeGraphique justes = composer(TypeDeGraphique.BARRES, points(50));
            assertThat(justes.points()).hasSize(50);
            assertThat(justes.tronque()).isFalse();
            assertThat(composer(TypeDeGraphique.LIGNES, points(401)).points()).hasSize(400);
            assertThat(composer(TypeDeGraphique.LIGNES, points(3)).points()).extracting(PointDeGraphique::etiquette)
                    .containsExactly(new Cellule.Texte("g1"), new Cellule.Texte("g2"), new Cellule.Texte("g3"));
        }

        @Test
        @DisplayName("un anneau range ses parts de la plus grande à la plus petite, sans les valeurs vides")
        void anneauRange() {
            List<PointDeGraphique> lus = List.of(point("a", 1), PointDeGraphique.de(new Cellule.Texte("b"), null),
                    point("c", 5), point("d", 0));
            DonneesDeGraphique anneau = composer(TypeDeGraphique.ANNEAU, lus);
            assertThat(anneau.points()).containsExactly(point("c", 5), point("a", 1), point("d", 0));
            assertThat(anneau.tronque()).isFalse();
        }

        @Test
        @DisplayName("au-delà de six parts, l'anneau garde les cinq plus grandes et réunit le reste en « autres »")
        void anneauAutres() {
            DonneesDeGraphique anneau = composer(TypeDeGraphique.ANNEAU, points(8));
            assertThat(anneau.points()).hasSize(6);
            assertThat(anneau.points().subList(0, 5)).extracting(p -> p.nombre().orElseThrow().intValue())
                    .containsExactly(8, 7, 6, 5, 4);
            PointDeGraphique autres = anneau.points().get(5);
            assertThat(autres.autres()).isTrue();
            assertThat(autres.etiquette()).isEqualTo(new Cellule.Vide());
            assertThat(autres.nombre()).contains(BigDecimal.valueOf(6));
            assertThat(composer(TypeDeGraphique.ANNEAU, points(6)).points()).hasSize(6)
                    .noneMatch(PointDeGraphique::autres);
        }

        @Test
        @DisplayName("un anneau refuse une part négative, et plus de 1000 groupes")
        void anneauRefuse() {
            assertThatThrownBy(() -> composer(TypeDeGraphique.ANNEAU, List.of(point("a", 3), point("b", -1))))
                    .hasMessageContaining("part négative");
            List<PointDeGraphique> trop = new ArrayList<>(points(RequeteDeGraphique.GROUPES_D_UN_ANNEAU_AU_PLUS + 1));
            assertThatThrownBy(() -> composer(TypeDeGraphique.ANNEAU, trop)).hasMessageContaining("Plus de 1000 groupes");
            assertThat(composer(TypeDeGraphique.ANNEAU, points(RequeteDeGraphique.GROUPES_D_UN_ANNEAU_AU_PLUS))
                    .points()).hasSize(6);
        }
    }

    @Nested
    @DisplayName("Tableaux de bord")
    class Tableaux {

        private final TuileDeTableau tuile = new TuileDeTableau(" Demandes par état ", barresParEtat());
        private final TableauDeBord.Contenu contenu = new TableauDeBord.Contenu(" Suivi ", List.of(tuile),
                PorteeDuPartage.ETABLISSEMENT);

        @Test
        @DisplayName("une tuile porte un titre borné et son graphique")
        void tuile() {
            assertThat(tuile.titre()).isEqualTo("Demandes par état");
            assertThatThrownBy(() -> new TuileDeTableau(" ", barresParEtat())).hasMessageContaining("porte un titre");
            assertThatThrownBy(() -> new TuileDeTableau(null, barresParEtat())).hasMessageContaining("porte un titre");
            assertThatThrownBy(() -> new TuileDeTableau("x".repeat(121), barresParEtat()))
                    .hasMessageContaining("120 caractères");
            assertThat(new TuileDeTableau("x".repeat(120), barresParEtat()).titre()).hasSize(120);
            assertThatThrownBy(() -> new TuileDeTableau("t", null)).hasMessageContaining("son graphique");
        }

        @Test
        @DisplayName("un tableau nouveau est daté, nommé, partagé ou personnel")
        void nouveau() {
            TableauDeBord tableau = TableauDeBord.nouveau(UUID.randomUUID(), ICI, "louise", contenu, MAINTENANT);
            assertThat(tableau.nom()).isEqualTo("Suivi");
            assertThat(tableau.creeA()).isEqualTo(MAINTENANT).isEqualTo(tableau.modifieA());
            assertThat(tableau.estPartage()).isTrue();
            assertThat(tableau.estVisiblePar("marc")).isTrue();
            assertThat(tableau.appartientA("marc")).isFalse();
            TableauDeBord personnel = TableauDeBord.nouveau(UUID.randomUUID(), ICI, "louise",
                    new TableauDeBord.Contenu("Mien", List.of(tuile), null), MAINTENANT);
            assertThat(personnel.partage()).isEqualTo(PorteeDuPartage.PERSONNELLE);
            assertThat(personnel.estVisiblePar("louise")).isTrue();
            assertThat(personnel.estVisiblePar("marc")).isFalse();
        }

        @Test
        @DisplayName("un tableau porte identifiant, établissement et auteur, et des dates cohérentes")
        void invariants() {
            UUID id = UUID.randomUUID();
            List<TuileDeTableau> tuiles = List.of(tuile);
            PorteeDuPartage perso = PorteeDuPartage.PERSONNELLE;
            assertThatThrownBy(() -> new TableauDeBord(null, ICI, "l", "n", tuiles, perso, MAINTENANT, MAINTENANT))
                    .hasMessageContaining("son auteur");
            assertThatThrownBy(() -> new TableauDeBord(id, null, "l", "n", tuiles, perso, MAINTENANT, MAINTENANT))
                    .hasMessageContaining("son auteur");
            assertThatThrownBy(() -> new TableauDeBord(id, ICI, null, "n", tuiles, perso, MAINTENANT, MAINTENANT))
                    .hasMessageContaining("son auteur");
            assertThatThrownBy(() -> new TableauDeBord(id, ICI, " ", "n", tuiles, perso, MAINTENANT, MAINTENANT))
                    .hasMessageContaining("son auteur");
            assertThatThrownBy(() -> new TableauDeBord(id, ICI, "l", "n", tuiles, perso, null, MAINTENANT))
                    .hasMessageContaining("daté");
            assertThatThrownBy(() -> new TableauDeBord(id, ICI, "l", "n", tuiles, perso, MAINTENANT, null))
                    .hasMessageContaining("daté");
            assertThatThrownBy(() -> new TableauDeBord(id, ICI, "l", "n", tuiles, perso, MAINTENANT,
                    MAINTENANT.minusSeconds(1))).hasMessageContaining("daté");
        }

        @Test
        @DisplayName("un tableau a un nom borné, de une à douze tuiles, et ne se partage pas à une équipe")
        void bornes() {
            assertThatThrownBy(() -> contenuEn(" ", List.of(tuile), null)).hasMessageContaining("porte un nom");
            assertThatThrownBy(() -> contenuEn(null, List.of(tuile), null)).hasMessageContaining("porte un nom");
            assertThatThrownBy(() -> contenuEn("x".repeat(121), List.of(tuile), null))
                    .hasMessageContaining("120 caractères");
            assertThat(contenuEn("x".repeat(120), List.of(tuile), null).nom()).hasSize(120);
            assertThatThrownBy(() -> contenuEn("n", List.of(), null)).hasMessageContaining("au moins une tuile");
            assertThatThrownBy(() -> contenuEn("n", null, null)).hasMessageContaining("au moins une tuile");
            assertThatThrownBy(() -> contenuEn("n", Collections.nCopies(13, tuile), null))
                    .hasMessageContaining("au plus 12 tuiles");
            assertThat(contenuEn("n", Collections.nCopies(12, tuile), null).tuiles()).hasSize(12);
            assertThatThrownBy(() -> contenuEn("n", List.of(tuile), PorteeDuPartage.EQUIPE))
                    .hasMessageContaining("pour soi ou se partage à l'établissement");
        }

        private TableauDeBord contenuEn(String nom, List<TuileDeTableau> tuiles, PorteeDuPartage partage) {
            return TableauDeBord.nouveau(UUID.randomUUID(), ICI, "louise", new TableauDeBord.Contenu(nom, tuiles,
                    partage), MAINTENANT);
        }

        @Test
        @DisplayName("seul l'auteur modifie son tableau; la date de modification ne précède jamais la création")
        void modifier() {
            TableauDeBord tableau = TableauDeBord.nouveau(UUID.randomUUID(), ICI, "louise", contenu, MAINTENANT);
            TableauDeBord.Contenu autre = new TableauDeBord.Contenu("Autre", List.of(tuile, tuile),
                    PorteeDuPartage.PERSONNELLE);
            TableauDeBord modifie = tableau.modifier("louise", autre, MAINTENANT.plusSeconds(60));
            assertThat(modifie.identifiant()).isEqualTo(tableau.identifiant());
            assertThat(modifie.nom()).isEqualTo("Autre");
            assertThat(modifie.tuiles()).hasSize(2);
            assertThat(modifie.creeA()).isEqualTo(MAINTENANT);
            assertThat(modifie.modifieA()).isEqualTo(MAINTENANT.plusSeconds(60));
            assertThat(tableau.modifier("louise", autre, MAINTENANT.minusSeconds(60)).modifieA()).isEqualTo(MAINTENANT);
            assertThatThrownBy(() -> tableau.modifier("marc", autre, MAINTENANT))
                    .hasMessageContaining("Seule la personne");
        }
    }
}
