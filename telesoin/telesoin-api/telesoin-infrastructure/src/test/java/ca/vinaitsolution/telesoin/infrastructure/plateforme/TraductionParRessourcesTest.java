package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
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

    @Test
    @DisplayName("un fichier de langue livré mais illisible est une erreur de livraison, jamais une langue vide")
    void fichierIllisible() throws Exception {
        TraductionDesLibelles isolee = (TraductionDesLibelles) new ChargeurAuFichierIllisible()
                .loadClass(TraductionParRessources.class.getName()).getConstructor().newInstance();

        assertThat(isolee.traduire("ia.systeme.guide.nom")).as("le français reste lisible")
                .contains("Guide de l'application");
        assertThatThrownBy(() -> isolee.traduire("ia.systeme.guide.nom", new LangueDeLibelle("xx")))
                .isInstanceOf(UncheckedIOException.class)
                .hasMessage("Libellés illisibles : /i18n/libelles_xx.properties")
                .hasRootCauseMessage("support illisible");
    }

    /*
     * La classe sous essai est redéfinie dans ce chargeur pour que son fichier « xx » vienne d'un support qui échoue à
     * la lecture : la ressource se lit par le chargeur de la classe, que rien d'autre ne permet de substituer.
     */
    private static final class ChargeurAuFichierIllisible extends ClassLoader {

        private static final String ILLISIBLE = "i18n/libelles_xx.properties";

        ChargeurAuFichierIllisible() {
            super(TraductionParRessourcesTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String nom, boolean resoudre) throws ClassNotFoundException {
            if (!TraductionParRessources.class.getName().equals(nom)) {
                return super.loadClass(nom, resoudre);
            }
            synchronized (getClassLoadingLock(nom)) {
                Class<?> chargee = findLoadedClass(nom);
                if (chargee != null) {
                    return chargee;
                }
                try (InputStream octets = getParent().getResourceAsStream(nom.replace('.', '/') + ".class")) {
                    byte[] code = octets.readAllBytes();
                    // Le domaine de protection de l'original situe la classe : sans emplacement, JaCoCo ne
                    // l'instrumente pas.
                    return defineClass(nom, code, 0, code.length, TraductionParRessources.class.getProtectionDomain());
                } catch (IOException erreur) {
                    throw new ClassNotFoundException(nom, erreur);
                }
            }
        }

        @Override
        public InputStream getResourceAsStream(String nom) {
            if (!ILLISIBLE.equals(nom)) {
                return super.getResourceAsStream(nom);
            }
            return new InputStream() {
                @Override
                public int read() throws IOException {
                    throw new IOException("support illisible");
                }
            };
        }
    }
}
