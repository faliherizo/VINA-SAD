package ca.vinaitsolution.telesoin.domain.libelle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Catalogue des libellés livrés de l'interface (critère 1.2, ADR-0087)")
class CatalogueDesLibellesTest {

    static final LangueDeLibelle EN = new LangueDeLibelle("en");
    static final CleDeLibelle MENU = new CleDeLibelle("navigation.administration.libelle");
    static final CleDeLibelle BANDEAU = new CleDeLibelle("coquille.environnement.bandeau");

    static CatalogueDesLibelles catalogue() {
        return CatalogueDesLibelles.constituer(Map.of(
                LangueDeLibelle.FRANCAIS, Map.of(MENU, "Administration", BANDEAU, "Environnement de {{nom}}"),
                EN, Map.of(MENU, "Administration", BANDEAU, "{{nom}} environment")));
    }

    @Test
    @DisplayName("donne la valeur livrée d'une clé connue, par langue; langues et clés triées")
    void livre() {
        CatalogueDesLibelles catalogue = catalogue();

        assertThat(catalogue.livre(BANDEAU, EN)).isEqualTo("{{nom}} environment");
        assertThat(catalogue.livres(LangueDeLibelle.FRANCAIS)).containsEntry(MENU, "Administration");
        assertThat(catalogue.langues()).containsExactly(EN, LangueDeLibelle.FRANCAIS);
        assertThat(catalogue.cles()).containsExactly(BANDEAU, MENU);
        assertThat(catalogue.exigerCle(MENU)).isSameAs(MENU);
    }

    @Test
    @DisplayName("une clé que l'anglais n'a pas encore traduite y vaut sa valeur française (ADR-0108)")
    void repliSurLeFrancais() {
        CatalogueDesLibelles catalogue = CatalogueDesLibelles.constituer(Map.of(
                LangueDeLibelle.FRANCAIS, Map.of(MENU, "Administration", BANDEAU, "Environnement de {{nom}}"),
                EN, Map.of(MENU, "Settings")));

        assertThat(catalogue.livre(MENU, EN)).isEqualTo("Settings");
        assertThat(catalogue.livre(BANDEAU, EN)).isEqualTo("Environnement de {{nom}}");
        assertThat(catalogue.livres(EN)).containsOnlyKeys(BANDEAU, MENU);
        assertThat(catalogue.livres(LangueDeLibelle.FRANCAIS)).containsEntry(MENU, "Administration");
        assertThat(catalogue.traduction(MENU, EN)).as("ADR-0123 : la traduction déclarée").contains("Settings");
        assertThat(catalogue.traduction(BANDEAU, EN)).as("sans le repli sur le français").isEmpty();
        assertThat(catalogue.traduction(MENU, new LangueDeLibelle("es"))).isEmpty();
    }

    @Test
    @DisplayName("refuse une clé inconnue ou une langue non livrée")
    void inconnues() {
        CatalogueDesLibelles catalogue = catalogue();

        assertThatThrownBy(() -> catalogue.livre(new CleDeLibelle("navigation.inconnue"), EN))
                .isInstanceOf(LibelleInvalide.class).hasMessageContaining("Aucun libellé de l'interface ne porte");
        assertThatThrownBy(() -> catalogue.livres(new LangueDeLibelle("es")))
                .isInstanceOf(LibelleInvalide.class).hasMessageContaining("pas livrés en « es »");
    }

    @Test
    @DisplayName("un fichier livré incohérent empêche le démarrage : sans français, clés ou paramètres discordants")
    void incoherences() {
        assertThatThrownBy(() -> CatalogueDesLibelles.constituer(null)).isInstanceOf(LibelleInvalide.class);
        assertThatThrownBy(() -> CatalogueDesLibelles.constituer(Map.of(EN, Map.of(MENU, "Administration"))))
                .hasMessageContaining("au moins en français");
        assertThatThrownBy(() -> CatalogueDesLibelles.constituer(Map.of(LangueDeLibelle.FRANCAIS,
                Map.of(MENU, "Administration"), EN, Map.of(BANDEAU, "{{nom}}"))))
                .hasMessageContaining("une clé que le français ne déclare pas");
        assertThatThrownBy(() -> CatalogueDesLibelles.constituer(Map.of(LangueDeLibelle.FRANCAIS,
                Map.of(BANDEAU, "De {{nom}}"), EN, Map.of(BANDEAU, "Of {{autre}}"))))
                .hasMessageContaining("n'a pas les paramètres du français");
    }

    @Test
    @DisplayName("clés et langues : forme vérifiée, étiquette IETF ramenée à sa langue, français à défaut")
    void objetsValeur() {
        assertThat(new CleDeLibelle("a.b").toString()).isEqualTo("a.b");
        assertThat(new CleDeLibelle("a.b").compareTo(new CleDeLibelle("a.c"))).isNegative();
        for (String fautive : new String[] {null, "seul", "Navigation.x", "a..b", "a.b c", "a." + "b".repeat(159)}) {
            assertThatThrownBy(() -> new CleDeLibelle(fautive)).as(fautive).isInstanceOf(LibelleInvalide.class);
        }
        assertThat(new LangueDeLibelle(" EN ").code()).isEqualTo("en");
        assertThat(EN.toString()).isEqualTo("en");
        for (String fautive : new String[] {null, "fra", "f1"}) {
            assertThatThrownBy(() -> new LangueDeLibelle(fautive)).as(fautive).isInstanceOf(LibelleInvalide.class);
        }
        assertThat(LangueDeLibelle.depuisEtiquette("en-US,en;q=0.9")).isEqualTo(EN);
        assertThat(LangueDeLibelle.depuisEtiquette("fr-CA")).isEqualTo(LangueDeLibelle.FRANCAIS);
        assertThat(LangueDeLibelle.depuisEtiquette(null)).isEqualTo(LangueDeLibelle.FRANCAIS);
        assertThat(LangueDeLibelle.depuisEtiquette("*")).isEqualTo(LangueDeLibelle.FRANCAIS);
        assertThat(LangueDeLibelle.depuisEtiquette("*;q=0.5")).isEqualTo(LangueDeLibelle.FRANCAIS);
    }

    @Test
    @DisplayName("les paramètres d'interpolation se lisent {{nom}}, espaces tolérés, sans doublon")
    void parametres() {
        assertThat(ParametresDInterpolation.de("{{b}} et {{ a }} puis {{b}}, mais pas {nom} ni {{1}}"))
                .containsExactly("a", "b");
        assertThat(ParametresDInterpolation.de("Aucun")).isEmpty();
    }
}
