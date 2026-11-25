package ca.vinaitsolution.telesoin.domain.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Catalogue analytique : liste blanche des vues, colonnes et filtres (critère 11.3, ADR-0098)")
class CatalogueAnalytiqueTest {

    private static final ColonneAnalytique ETAT = new ColonneAnalytique("etat", NatureDeColonne.TEXTE, "État");
    private static final ColonneAnalytique HEURES = new ColonneAnalytique("heures", NatureDeColonne.NOMBRE, "Délai");
    private static final ColonneAnalytique RECUE = new ColonneAnalytique("recue_a", NatureDeColonne.INSTANT, "Reçue");
    private static final ColonneAnalytique JOUR = new ColonneAnalytique("jour", NatureDeColonne.DATE, "Jour");
    private static final ColonneAnalytique ANNULEE = new ColonneAnalytique("annulee", NatureDeColonne.BOOLEEN, "Annulée");
    private static final VueAnalytique DEMANDES = new VueAnalytique("demandes", " Demandes ",
            List.of(ETAT, HEURES, RECUE, JOUR, ANNULEE));
    private static final CatalogueAnalytique CATALOGUE = new CatalogueAnalytique(List.of(DEMANDES));

    private static DefinitionDeRapport definition(List<String> colonnes, DefinitionDeRapport.Filtre... filtres) {
        return new DefinitionDeRapport("demandes", colonnes, List.of(filtres), false);
    }

    @Nested
    @DisplayName("Vues et colonnes")
    class VuesEtColonnes {

        @Test
        @DisplayName("une colonne a un nom d'identifiant SQL simple, une nature et une description")
        void colonne() {
            assertThat(new ColonneAnalytique("a_1", NatureDeColonne.TEXTE, " x ").description()).isEqualTo("x");
            assertThatThrownBy(() -> new ColonneAnalytique("A;drop", NatureDeColonne.TEXTE, "x"))
                    .isInstanceOf(RequeteAnalytiqueInvalide.class).hasMessageContaining("invalide");
            assertThatThrownBy(() -> new ColonneAnalytique(null, NatureDeColonne.TEXTE, "x"))
                    .isInstanceOf(RequeteAnalytiqueInvalide.class);
            assertThatThrownBy(() -> new ColonneAnalytique("a", null, "x"))
                    .hasMessageContaining("nature");
            assertThatThrownBy(() -> new ColonneAnalytique("a", NatureDeColonne.TEXTE, " "))
                    .hasMessageContaining("documentée");
            assertThatThrownBy(() -> new ColonneAnalytique("a", NatureDeColonne.TEXTE, null))
                    .hasMessageContaining("documentée");
        }

        @Test
        @DisplayName("une vue est nommée, documentée, a des colonnes uniques")
        void vue() {
            assertThat(DEMANDES.description()).isEqualTo("Demandes");
            assertThat(DEMANDES.colonne("etat")).contains(ETAT);
            assertThat(DEMANDES.colonne("absente")).isEmpty();
            assertThatThrownBy(() -> new VueAnalytique("x y", "d", List.of(ETAT))).hasMessageContaining("invalide");
            assertThatThrownBy(() -> new VueAnalytique(null, "d", List.of(ETAT))).hasMessageContaining("invalide");
            assertThatThrownBy(() -> new VueAnalytique("v", "", List.of(ETAT))).hasMessageContaining("documentée");
            assertThatThrownBy(() -> new VueAnalytique("v", null, List.of(ETAT))).hasMessageContaining("documentée");
            assertThatThrownBy(() -> new VueAnalytique("v", "d", null)).hasMessageContaining("aucune colonne");
            assertThatThrownBy(() -> new VueAnalytique("v", "d", List.of(ETAT, ETAT))).hasMessageContaining("deux fois");
            assertThatThrownBy(() -> DEMANDES.exigerColonne("nom")).hasMessageContaining("pas de colonne « nom »");
        }

        @Test
        @DisplayName("le catalogue ne déclare une vue qu'une fois, et refuse une vue absente")
        void catalogue() {
            assertThat(new CatalogueAnalytique(null).vues()).isEmpty();
            assertThatThrownBy(() -> new CatalogueAnalytique(List.of(DEMANDES, DEMANDES)))
                    .hasMessageContaining("deux fois");
            assertThat(CATALOGUE.vue("demandes")).contains(DEMANDES);
            assertThatThrownBy(() -> CATALOGUE.exigerVue("usager")).isInstanceOf(RequeteAnalytiqueInvalide.class)
                    .hasMessageContaining("Aucune vue analytique « usager »");
        }

        @Test
        @DisplayName("toutes les colonnes d'une vue, sans filtre, pour le flux")
        void toutes() {
            RequeteAnalytique requete = CATALOGUE.toutes("demandes");
            assertThat(requete.colonnes()).isEqualTo(DEMANDES.colonnes());
            assertThat(requete.filtres()).isEmpty();
            assertThat(requete.compter()).isFalse();
            assertThat(requete.entetes()).containsExactly("etat", "heures", "recue_a", "jour", "annulee");
        }
    }

    @Nested
    @DisplayName("Définitions")
    class Definitions {

        @Test
        @DisplayName("une définition désigne une vue et 1 à 20 colonnes distinctes, au plus 10 filtres")
        void forme() {
            assertThatThrownBy(() -> new DefinitionDeRapport(" ", List.of("etat"), List.of(), false))
                    .hasMessageContaining("vue");
            assertThatThrownBy(() -> new DefinitionDeRapport(null, List.of("etat"), List.of(), false))
                    .hasMessageContaining("vue");
            assertThatThrownBy(() -> new DefinitionDeRapport("demandes", null, List.of(), false))
                    .hasMessageContaining("au moins une colonne");
            assertThatThrownBy(() -> new DefinitionDeRapport("demandes", Collections.nCopies(21, "x"), null, false))
                    .hasMessageContaining("20 colonnes");
            assertThatThrownBy(() -> new DefinitionDeRapport("demandes", List.of("etat", " etat"), null, false))
                    .hasMessageContaining("qu'une fois");
            DefinitionDeRapport.Filtre filtre = new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.EGAL, "x");
            assertThatThrownBy(() -> new DefinitionDeRapport("demandes", List.of("etat"),
                    Collections.nCopies(11, filtre), false)).hasMessageContaining("10 filtres");
            DefinitionDeRapport retenue = new DefinitionDeRapport(" demandes ", List.of(" etat "), null, true);
            assertThat(retenue.vue()).isEqualTo("demandes");
            assertThat(retenue.colonnes()).containsExactly("etat");
            assertThat(retenue.filtres()).isEmpty();
        }

        @Test
        @DisplayName("un filtre nomme sa colonne, sa comparaison et une valeur d'au plus 200 caractères")
        void filtre() {
            assertThatThrownBy(() -> new DefinitionDeRapport.Filtre(" ", OperateurDeFiltre.EGAL, "x"))
                    .hasMessageContaining("nomme sa colonne");
            assertThatThrownBy(() -> new DefinitionDeRapport.Filtre(null, OperateurDeFiltre.EGAL, "x"))
                    .hasMessageContaining("nomme sa colonne");
            assertThatThrownBy(() -> new DefinitionDeRapport.Filtre("etat", null, "x"))
                    .hasMessageContaining("nomme sa colonne");
            assertThatThrownBy(() -> new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.EGAL, " "))
                    .hasMessageContaining("attend une valeur");
            assertThatThrownBy(() -> new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.EGAL, null))
                    .hasMessageContaining("attend une valeur");
            assertThatThrownBy(() -> new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.EGAL, "x".repeat(201)))
                    .hasMessageContaining("200 caractères");
            assertThat(new DefinitionDeRapport.Filtre(" etat ", OperateurDeFiltre.EGAL, " x ").valeur()).isEqualTo("x");
        }

        @Test
        @DisplayName("la validation ne garde que des colonnes du dictionnaire, et interprète chaque valeur")
        void validation() {
            RequeteAnalytique requete = CATALOGUE.valider(new DefinitionDeRapport("demandes", List.of("etat"),
                    List.of(new DefinitionDeRapport.Filtre("heures", OperateurDeFiltre.AU_MOINS, "1,5"),
                            new DefinitionDeRapport.Filtre("recue_a", OperateurDeFiltre.AU_PLUS, "2026-11-20"),
                            new DefinitionDeRapport.Filtre("jour", OperateurDeFiltre.EGAL, "2026-11-01"),
                            new DefinitionDeRapport.Filtre("annulee", OperateurDeFiltre.EGAL, "Oui"),
                            new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.CONTIENT, "recu")), true));
            assertThat(requete.entetes()).containsExactly("etat", RequeteAnalytique.COMPTE);
            assertThat(requete.filtres()).extracting(RequeteAnalytique.Filtre::valeur).containsExactly(
                    new ValeurDeFiltre.Nombre(new BigDecimal("1.5")),
                    new ValeurDeFiltre.Jour(LocalDate.parse("2026-11-20")),
                    new ValeurDeFiltre.Jour(LocalDate.parse("2026-11-01")),
                    new ValeurDeFiltre.Booleen(true), new ValeurDeFiltre.Texte("recu"));
            assertThatThrownBy(() -> CATALOGUE.valider(definition(List.of("nom"))))
                    .hasMessageContaining("pas de colonne « nom »");
            assertThatThrownBy(() -> CATALOGUE.valider(definition(List.of("etat"),
                    new DefinitionDeRapport.Filtre("usager_id", OperateurDeFiltre.EGAL, "x"))))
                    .hasMessageContaining("pas de colonne « usager_id »");
        }

        @ParameterizedTest(name = "{0} {1} « {2} » → {3}")
        @CsvSource({
                "etat, AU_MOINS, 3, ne s'applique pas",
                "annulee, CONTIENT, vrai, ne s'applique pas",
                "heures, CONTIENT, 3, ne s'applique pas",
                "heures, EGAL, trois, n'est pas un nombre",
                "recue_a, EGAL, hier, AAAA-MM-JJ",
                "jour, AU_MOINS, 01/11/2026, AAAA-MM-JJ",
                "annulee, EGAL, peut-être, « vrai » ou « faux »",
        })
        @DisplayName("une comparaison ou une valeur que la nature de la colonne refuse")
        void refus(String colonne, OperateurDeFiltre operateur, String valeur, String message) {
            assertThatThrownBy(() -> CATALOGUE.valider(definition(List.of("etat"),
                    new DefinitionDeRapport.Filtre(colonne, operateur, valeur))))
                    .isInstanceOf(RequeteAnalytiqueInvalide.class).hasMessageContaining(message);
        }

        @ParameterizedTest(name = "« {0} » vaut {1}")
        @CsvSource({"vrai, true", "oui, true", "TRUE, true", "faux, false", "non, false", "false, false"})
        @DisplayName("un booléen se saisit en français ou en anglais")
        void booleens(String saisie, boolean attendu) {
            assertThat(NatureDeColonne.BOOLEEN.interpreter("c", saisie)).isEqualTo(new ValeurDeFiltre.Booleen(attendu));
        }

        @Test
        @DisplayName("chaque nature dit ses comparaisons")
        void comparaisons() {
            assertThat(NatureDeColonne.TEXTE.comparaisons())
                    .containsExactlyInAnyOrder(OperateurDeFiltre.CONTIENT, OperateurDeFiltre.EGAL);
            assertThat(NatureDeColonne.BOOLEEN.comparaisons()).containsExactly(OperateurDeFiltre.EGAL);
            assertThat(NatureDeColonne.INSTANT.admet(OperateurDeFiltre.AU_PLUS)).isTrue();
            assertThat(NatureDeColonne.DATE.admet(OperateurDeFiltre.CONTIENT)).isFalse();
        }
    }
}
