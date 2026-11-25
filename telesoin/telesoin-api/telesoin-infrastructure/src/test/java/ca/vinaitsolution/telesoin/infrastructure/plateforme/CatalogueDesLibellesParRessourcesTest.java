package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargesDeLibelles;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Libellés livrés de l'interface, lus dans les fichiers i18n (critère 1.2, ADR-0087)")
class CatalogueDesLibellesParRessourcesTest {

    @Test
    @DisplayName("français et anglais, mêmes paramètres; l'UTF-8 est lu tel quel")
    void livres() {
        CatalogueDesLibelles catalogue = new CatalogueDesLibellesParRessources().charger();
        LangueDeLibelle anglais = new LangueDeLibelle("en");

        assertThat(catalogue.langues()).containsExactly(anglais, LangueDeLibelle.FRANCAIS);
        assertThat(catalogue.cles()).hasSizeGreaterThan(100);
        assertThat(catalogue.livre(new CleDeLibelle("navigation.a-propos.libelle"), LangueDeLibelle.FRANCAIS))
                .isEqualTo("À propos");
        assertThat(catalogue.livre(new CleDeLibelle("navigation.administration.libelles-de-l-interface.libelle"),
                anglais)).isEqualTo("Interface labels");
        assertThat(catalogue.livre(new CleDeLibelle("coquille.environnement.bandeau"), LangueDeLibelle.FRANCAIS))
                .contains("{{environnement}}");
    }

    @Test
    @DisplayName("le fichier anglais livré traduit chaque clé du français : le repli ne sert qu'aux surcharges et aux ajouts")
    void anglaisComplet() {
        CatalogueDesLibellesParRessources ressources = new CatalogueDesLibellesParRessources();

        assertThat(ressources.lire("i18n/interface_en.properties").keySet())
                .as("clés livrées en anglais (ADR-0108)")
                .containsExactlyInAnyOrderElementsOf(ressources.lire("i18n/interface_fr.properties").keySet());
    }

    @Test
    @DisplayName("chaque texte livré peut être surchargé à sa longueur : aucun ne dépasse la limite d'une surcharge")
    void longueurs() {
        CatalogueDesLibelles catalogue = new CatalogueDesLibellesParRessources().charger();

        catalogue.langues().forEach(langue -> assertThat(catalogue.livres(langue).values())
                .allMatch(texte -> texte.length() <= SurchargesDeLibelles.LONGUEUR_MAXIMALE));
    }

    @Test
    @DisplayName("un fichier absent ou illisible empêche le démarrage")
    void absentOuIllisible() {
        assertThatThrownBy(() -> new CatalogueDesLibellesParRessources().lire("i18n/absent.properties"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("i18n/absent.properties");
        ClassLoader illisible = new ClassLoader(null) {
            @Override
            public InputStream getResourceAsStream(String nom) {
                return new InputStream() {
                    @Override
                    public int read() throws IOException {
                        throw new IOException("disque illisible");
                    }
                };
            }
        };
        assertThatThrownBy(() -> new CatalogueDesLibellesParRessources(illisible).charger())
                .isInstanceOf(UncheckedIOException.class).hasMessageContaining("disque illisible");
    }
}
