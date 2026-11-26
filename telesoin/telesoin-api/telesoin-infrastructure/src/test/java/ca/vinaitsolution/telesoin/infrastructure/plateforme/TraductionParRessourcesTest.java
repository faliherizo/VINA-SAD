package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Libellés traduits lus dans les ressources, en français et dans une autre langue (critère 1.2, ADR-0122). */
class TraductionParRessourcesTest {

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");

    private final TraductionParRessources traduction = new TraductionParRessources();

    @Test
    @DisplayName("le français répond par les deux voies; une clé inconnue rend vide")
    void francais() {
        assertThat(traduction.traduire("ia.systeme.guide.nom")).contains("Guide de l'application");
        assertThat(traduction.traduire("ia.systeme.guide.nom", LangueDeLibelle.FRANCAIS))
                .contains("Guide de l'application");
        assertThat(traduction.traduire("cle.inconnue")).isEmpty();
    }

    @Test
    @DisplayName("une autre langue ne répond que pour ce qui y est rédigé, sans repli implicite sur le français")
    void autreLangue() {
        assertThat(traduction.traduire("ia.systeme.guide.nom", ANGLAIS)).contains("Application guide");
        assertThat(traduction.traduire("module.plateforme.libelle", ANGLAIS))
                .as("rédigée en français seulement").isEmpty();
        assertThat(traduction.traduire("ia.systeme.guide.nom", new LangueDeLibelle("de")))
                .as("langue non livrée").isEmpty();
    }

    @Test
    @DisplayName("chaque rubrique des systèmes d'IA est rédigée en anglais : aucune fiche ne reste en français")
    void systemesDIaEnAnglais() throws Exception {
        Properties francais = new Properties();
        try (Reader lecteur = new InputStreamReader(
                TraductionParRessourcesTest.class.getResourceAsStream("/i18n/libelles.properties"),
                StandardCharsets.UTF_8)) {
            francais.load(lecteur);
        }
        List<String> manquantes = francais.stringPropertyNames().stream()
                .filter(cle -> cle.startsWith("ia.systeme."))
                .filter(cle -> traduction.traduire(cle, ANGLAIS).isEmpty())
                .sorted()
                .toList();

        assertThat(francais.stringPropertyNames()).anyMatch(cle -> cle.startsWith("ia.systeme."));
        assertThat(manquantes).isEmpty();
    }
}
