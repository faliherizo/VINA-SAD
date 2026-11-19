package ca.vinaitsolution.telesoin.domain.rapport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 11.2 du Devis (ADR-0034) : filtres, tri, vues enregistrées et accès au détail. */
@DisplayName("Rapports : affichage, vues enregistrées et détail (critère 11.2)")
class AffichageEtVuesDesRapportsTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    private static final PortefeuilleRapport PERIODE = PortefeuilleRapport.derniersJours(30, MAINTENANT);
    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("CISSS-TEST");
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(UUID.randomUUID());

    /** Parc : famille, état (textes), nombre et réattributions (entiers). */
    private static Rapport parc(List<List<String>> lignes) {
        return new Rapport(TypeRapport.PARC, PERIODE, lignes, MAINTENANT);
    }

    private static final List<List<String>> LIGNES = List.of(
            List.of("Oxymètre", "EN_STOCK", "9", "1"),
            List.of("Balance", "ATTRIBUE", "10", "0"),
            List.of("Élastique", "ATTRIBUE", "", "2"),
            List.of("oxymètre portable", "EN_REPARATION", "4", "5"));

    private static AffichageDuRapport filtres(FiltreDeColonne... filtres) {
        return new AffichageDuRapport(List.of(filtres), Optional.empty());
    }

    private static AffichageDuRapport tri(String colonne, SensDuTri sens) {
        return new AffichageDuRapport(List.of(), Optional.of(new TriDeColonne(colonne, sens)));
    }

    private static List<String> premiereColonne(Rapport rapport) {
        return rapport.lignes().stream().map(ligne -> ligne.get(0)).toList();
    }

    @Nested
    @DisplayName("Filtres")
    class Filtres {

        @Test
        @DisplayName("« contient » ignore la casse et retient les lignes qui contiennent le texte")
        void contient() {
            Rapport filtre = filtres(new FiltreDeColonne("famille", OperateurDeFiltre.CONTIENT, " OXY ")).appliquer(parc(LIGNES));

            assertThat(premiereColonne(filtre)).containsExactly("Oxymètre", "oxymètre portable");
        }

        @Test
        @DisplayName("« égal » exige le texte entier, sans égard à la casse")
        void egalTexte() {
            Rapport filtre = filtres(new FiltreDeColonne("etat", OperateurDeFiltre.EGAL, "attribue")).appliquer(parc(LIGNES));

            assertThat(premiereColonne(filtre)).containsExactly("Balance", "Élastique");
        }

        @Test
        @DisplayName("sur une colonne numérique, les comparaisons portent sur des nombres et une cellule vide n'est jamais retenue")
        void numeriques() {
            assertThat(premiereColonne(filtres(new FiltreDeColonne("nombre", OperateurDeFiltre.AU_MOINS, "9"))
                    .appliquer(parc(LIGNES)))).containsExactly("Oxymètre", "Balance");
            assertThat(premiereColonne(filtres(new FiltreDeColonne("nombre", OperateurDeFiltre.AU_PLUS, "9"))
                    .appliquer(parc(LIGNES)))).containsExactly("Oxymètre", "oxymètre portable");
            assertThat(premiereColonne(filtres(new FiltreDeColonne("nombre", OperateurDeFiltre.EGAL, "10.0"))
                    .appliquer(parc(LIGNES)))).containsExactly("Balance");
            assertThat(premiereColonne(filtres(new FiltreDeColonne("nombre", OperateurDeFiltre.CONTIENT, "4"))
                    .appliquer(parc(LIGNES)))).containsExactly("oxymètre portable");
        }

        @Test
        @DisplayName("plusieurs filtres se cumulent")
        void cumul() {
            Rapport filtre = filtres(new FiltreDeColonne("etat", OperateurDeFiltre.EGAL, "ATTRIBUE"),
                    new FiltreDeColonne("reattributions", OperateurDeFiltre.AU_MOINS, "1")).appliquer(parc(LIGNES));

            assertThat(premiereColonne(filtre)).containsExactly("Élastique");
        }

        @Test
        @DisplayName("une cellule absente se lit comme vide")
        void celluleAbsente() {
            List<String> ligne = new java.util.ArrayList<>(Collections.nCopies(4, (String) null));
            ligne.set(2, "3");
            Rapport rapport = parc(List.of(ligne));

            assertThat(filtres(new FiltreDeColonne("famille", OperateurDeFiltre.CONTIENT, "x")).appliquer(rapport)
                    .lignes()).isEmpty();
        }

        @Test
        @DisplayName("refuse une colonne que le rapport ne déclare pas : la liste blanche est celle du type")
        void colonneInconnue() {
            assertThatThrownBy(() -> filtres(new FiltreDeColonne("nom; drop table usager", OperateurDeFiltre.EGAL, "x"))
                    .pour(TypeRapport.PARC))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'a pas de colonne");
        }

        @Test
        @DisplayName("refuse une comparaison numérique sur un texte, et un texte sur une colonne numérique")
        void typesIncompatibles() {
            assertThatThrownBy(() -> filtres(new FiltreDeColonne("famille", OperateurDeFiltre.AU_MOINS, "3"))
                    .pour(TypeRapport.PARC)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pas numérique");
            assertThatThrownBy(() -> filtres(new FiltreDeColonne("nombre", OperateurDeFiltre.EGAL, "beaucoup"))
                    .pour(TypeRapport.PARC)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pas un nombre");
        }

        @Test
        @DisplayName("un filtre nomme sa colonne, sa comparaison et une valeur d'au plus 200 caractères")
        void saisieDuFiltre() {
            assertThatThrownBy(() -> new FiltreDeColonne(null, OperateurDeFiltre.EGAL, "x"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FiltreDeColonne(" ", OperateurDeFiltre.EGAL, "x"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FiltreDeColonne("etat", null, "x")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FiltreDeColonne("etat", OperateurDeFiltre.EGAL, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FiltreDeColonne("etat", OperateurDeFiltre.EGAL, "  "))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("attend une valeur");
            assertThatThrownBy(() -> new FiltreDeColonne("etat", OperateurDeFiltre.EGAL, "x".repeat(201)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("200");
            assertThat(new FiltreDeColonne(" etat ", OperateurDeFiltre.EGAL, " x ")).isEqualTo(
                    new FiltreDeColonne("etat", OperateurDeFiltre.EGAL, "x"));
        }

        @Test
        @DisplayName("au plus dix filtres; un affichage vide est « brut »")
        void plafond() {
            FiltreDeColonne filtre = new FiltreDeColonne("etat", OperateurDeFiltre.CONTIENT, "A");
            assertThatThrownBy(() -> new AffichageDuRapport(Collections.nCopies(11, filtre), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("10 filtres");
            assertThat(new AffichageDuRapport(null, null).estBrut()).isTrue();
            assertThat(AffichageDuRapport.brut().estBrut()).isTrue();
            assertThat(filtres(filtre).estBrut()).isFalse();
            assertThat(tri("etat", SensDuTri.CROISSANT).estBrut()).isFalse();
            assertThat(OperateurDeFiltre.CONTIENT.estNumerique()).isFalse();
            assertThat(OperateurDeFiltre.AU_PLUS.estNumerique()).isTrue();
        }
    }

    @Nested
    @DisplayName("Tri")
    class Tri {

        @Test
        @DisplayName("trie les nombres numériquement, vides en tête, et dans les deux sens")
        void nombres() {
            assertThat(premiereColonne(tri("nombre", SensDuTri.CROISSANT).appliquer(parc(LIGNES))))
                    .containsExactly("Élastique", "oxymètre portable", "Oxymètre", "Balance");
            assertThat(premiereColonne(tri("nombre", SensDuTri.DECROISSANT).appliquer(parc(LIGNES))))
                    .containsExactly("Balance", "Oxymètre", "oxymètre portable", "Élastique");
        }

        @Test
        @DisplayName("trie les textes dans l'ordre alphabétique français, accents et casse compris")
        void textes() {
            assertThat(premiereColonne(tri("famille", null).appliquer(parc(LIGNES))))
                    .containsExactly("Balance", "Élastique", "Oxymètre", "oxymètre portable");
        }

        @Test
        @DisplayName("une cellule absente se trie comme vide")
        void celluleAbsente() {
            List<String> sansFamille = new java.util.ArrayList<>(List.of("x", "A", "1", "0"));
            sansFamille.set(0, null);
            Rapport rapport = parc(List.of(List.of("B", "A", "1", "0"), sansFamille));

            assertThat(premiereColonne(tri("famille", SensDuTri.CROISSANT).appliquer(rapport))).containsExactly(null, "B");
        }

        @Test
        @DisplayName("refuse un tri sans colonne ou sur une colonne inconnue")
        void colonneDuTri() {
            assertThatThrownBy(() -> new TriDeColonne(null, SensDuTri.CROISSANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TriDeColonne("", SensDuTri.CROISSANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> tri("inconnue", SensDuTri.CROISSANT).pour(TypeRapport.PARC))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("à trier");
        }

        @Test
        @DisplayName("le rapport filtré garde son type, sa période et son heure de production")
        void identite() {
            Rapport filtre = tri("famille", SensDuTri.CROISSANT).appliquer(parc(LIGNES));

            assertThat(filtre.type()).isEqualTo(TypeRapport.PARC);
            assertThat(filtre.portefeuille()).isEqualTo(PERIODE);
            assertThat(filtre.produitA()).isEqualTo(MAINTENANT);
        }
    }

    @Nested
    @DisplayName("Vues enregistrées")
    class Vues {

        private VueEnregistree.Parametres parametres() {
            return new VueEnregistree.Parametres(" Attente SAPA ", TypeRapport.DELAIS_DES_DEMANDES, 90, " est ",
                    filtres(new FiltreDeColonne("service", OperateurDeFiltre.CONTIENT, "soins")));
        }

        private VueEnregistree vue(VueEnregistree.Partage partage) {
            return VueEnregistree.nouvelle(UUID.randomUUID(), ETABLISSEMENT, "pilote", parametres(), partage, MAINTENANT);
        }

        @Test
        @DisplayName("garde ses paramètres normalisés et rejoue une période glissante sur son territoire")
        void parametresNormalises() {
            VueEnregistree.Parametres lus = parametres();
            PortefeuilleRapport portefeuille = lus.portefeuille(MAINTENANT);

            assertThat(lus.nom()).isEqualTo("Attente SAPA");
            assertThat(lus.codeTerritoire()).isEqualTo("EST");
            assertThat(portefeuille.fin()).isEqualTo(MAINTENANT);
            assertThat(portefeuille.debut()).isEqualTo(MAINTENANT.minus(Duration.ofDays(90)));
            assertThat(portefeuille.codeTerritoire()).isEqualTo("EST");
            assertThat(new VueEnregistree.Parametres("N", TypeRapport.PARC, 1, "  ", null).affichage().estBrut()).isTrue();
            assertThat(new VueEnregistree.Parametres("N", TypeRapport.PARC, 1, null, null).codeTerritoire()).isNull();
        }

        @Test
        @DisplayName("refuse un nom vide ou trop long, un rapport absent, une période hors de 1 à 460 jours, une colonne inconnue")
        void parametresInvalides() {
            assertThatThrownBy(() -> new VueEnregistree.Parametres(null, TypeRapport.PARC, 30, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree.Parametres(" ", TypeRapport.PARC, 30, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree.Parametres("x".repeat(121), TypeRapport.PARC, 30, null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("120");
            assertThatThrownBy(() -> new VueEnregistree.Parametres("N", null, 30, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree.Parametres("N", TypeRapport.PARC, 0, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree.Parametres("N", TypeRapport.PARC, 461, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree.Parametres("N", TypeRapport.PARC, 30, null,
                    tri("service", SensDuTri.CROISSANT))).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un partage d'équipe nomme son équipe, et seulement lui")
        void partage() {
            assertThat(new VueEnregistree.Partage(null, null).portee()).isEqualTo(PorteeDuPartage.PERSONNELLE);
            assertThat(VueEnregistree.Partage.personnel().estPartage()).isFalse();
            assertThat(new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, EQUIPE).equipeEventuelle()).contains(EQUIPE);
            assertThat(new VueEnregistree.Partage(PorteeDuPartage.ETABLISSEMENT, null).estPartage()).isTrue();
            assertThatThrownBy(() -> new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree.Partage(PorteeDuPartage.ETABLISSEMENT, EQUIPE))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se montre à son auteur, à l'équipe nommée ou à l'établissement selon son partage — jamais au-delà")
        void visibilite() {
            VueEnregistree personnelle = vue(VueEnregistree.Partage.personnel());
            VueEnregistree dEquipe = vue(new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, EQUIPE));
            VueEnregistree dEtablissement = vue(new VueEnregistree.Partage(PorteeDuPartage.ETABLISSEMENT, null));

            assertThat(personnelle.estVisiblePar("pilote", Set.of())).isTrue();
            assertThat(personnelle.estVisiblePar("autre", Set.of(EQUIPE))).isFalse();
            assertThat(dEquipe.estVisiblePar("autre", Set.of(EQUIPE))).isTrue();
            assertThat(dEquipe.estVisiblePar("autre", Set.of())).isFalse();
            assertThat(dEtablissement.estVisiblePar("autre", Set.of())).isTrue();
            assertThat(new VueEnregistree(UUID.randomUUID(), ETABLISSEMENT, "pilote", parametres(), null, MAINTENANT,
                    MAINTENANT).partage().portee()).isEqualTo(PorteeDuPartage.PERSONNELLE);
        }

        @Test
        @DisplayName("seul son auteur la modifie; la date de modification ne précède jamais la création")
        void modification() {
            VueEnregistree vue = vue(VueEnregistree.Partage.personnel());
            VueEnregistree.Parametres nouveaux = new VueEnregistree.Parametres("Parc", TypeRapport.PARC, 7, null, null);
            Instant plusTard = MAINTENANT.plusSeconds(60);

            VueEnregistree modifiee = vue.modifier("pilote", nouveaux, new VueEnregistree.Partage(
                    PorteeDuPartage.ETABLISSEMENT, null), plusTard);

            assertThat(modifiee.parametres()).isEqualTo(nouveaux);
            assertThat(modifiee.creeeA()).isEqualTo(MAINTENANT);
            assertThat(modifiee.modifieeA()).isEqualTo(plusTard);
            assertThat(modifiee.identifiant()).isEqualTo(vue.identifiant());
            assertThat(vue.modifier("pilote", nouveaux, null, MAINTENANT.minusSeconds(5)).modifieeA())
                    .isEqualTo(MAINTENANT);
            assertThatThrownBy(() -> vue.modifier("autre", nouveaux, null, plusTard))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Seule la personne");
        }

        @Test
        @DisplayName("exige son identifiant, son établissement, son auteur, ses paramètres et des dates ordonnées")
        void invariants() {
            UUID id = UUID.randomUUID();
            VueEnregistree.Parametres p = parametres();
            assertThatThrownBy(() -> new VueEnregistree(null, ETABLISSEMENT, "a", p, null, MAINTENANT, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree(id, null, "a", p, null, MAINTENANT, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree(id, ETABLISSEMENT, null, p, null, MAINTENANT, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree(id, ETABLISSEMENT, " ", p, null, MAINTENANT, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree(id, ETABLISSEMENT, "a", null, null, MAINTENANT, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree(id, ETABLISSEMENT, "a", p, null, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree(id, ETABLISSEMENT, "a", p, null, MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VueEnregistree(id, ETABLISSEMENT, "a", p, null, MAINTENANT,
                    MAINTENANT.minusSeconds(1))).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Accès au détail")
    class Detail {

        @Test
        @DisplayName("seuls les délais des demandes offrent un détail; les autres rapports le refusent en clair")
        void offert() {
            DetailOffert delais = DetailOffert.exiger(TypeRapport.DELAIS_DES_DEMANDES);

            assertThat(delais.dimensions()).containsExactly("service", "territoire", "intervalle");
            assertThat(delais.colonnes()).extracting(TypeRapport.ColonneRapport::nom)
                    .startsWith("usager", "equipe");
            assertThat(delais.chemin()).isEqualTo("/demandes/{reference}");
            assertThat(DetailOffert.de(TypeRapport.PARC)).isEmpty();
            assertThatThrownBy(() -> DetailOffert.exiger(TypeRapport.ALERTES))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'offre pas de détail");
        }

        @Test
        @DisplayName("une ligne se désigne par exactement ses dimensions; une valeur absente se lit vide")
        void ligne() {
            DetailOffert delais = DetailOffert.exiger(TypeRapport.DELAIS_DES_DEMANDES);
            Map<String, String> valeurs = new java.util.HashMap<>(Map.of("service", " Soins ", "intervalle", "X"));
            valeurs.put("territoire", null);

            assertThat(delais.ligne(valeurs)).containsExactly(Map.entry("service", "Soins"),
                    Map.entry("territoire", ""), Map.entry("intervalle", "X"));
            assertThatThrownBy(() -> delais.ligne(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> delais.ligne(Map.of("service", "S"))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> delais.ligne(Map.of("service", "x".repeat(201), "territoire", "",
                    "intervalle", "X"))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("200");
        }

        @Test
        @DisplayName("un élément porte sa référence, son usager et son équipe")
        void element() {
            IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
            assertThat(new LigneDeDetail("d1", usager, EQUIPE, null).valeurs()).isEmpty();
            assertThatThrownBy(() -> new LigneDeDetail(null, usager, EQUIPE, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new LigneDeDetail(" ", usager, EQUIPE, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new LigneDeDetail("d1", null, EQUIPE, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new LigneDeDetail("d1", usager, null, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le dictionnaire de données copie ses listes")
        void dictionnaire() {
            List<DictionnaireDeDonnees.Colonne> colonnes = new java.util.ArrayList<>(List.of(
                    new DictionnaireDeDonnees.Colonne("id", "uuid", true, "Identifiant")));
            DictionnaireDeDonnees.Table table = new DictionnaireDeDonnees.Table("t", "donnees/t.csv", "établissement",
                    "Table", colonnes);
            colonnes.clear();

            assertThat(table.colonnes()).hasSize(1);
            assertThat(new DictionnaireDeDonnees.Contenu("081", List.of(table),
                    List.of(new DictionnaireDeDonnees.Exclusion("x", "y"))).tables()).hasSize(1);
        }
    }
}
