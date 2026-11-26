package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.FormatMessage;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ProtocoleTransport;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.CatalogueDesLibellesParRessources;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Les valeurs codées que le serveur expose, dans la langue de la requête (critère 1.2, ADR-0123).
 *
 * <p>Ce qui est protégé : le fichier français reprend, mot pour mot, le libellé du domaine — sans quoi une page
 * française changerait de texte selon le chemin qui l'a servie —, et chaque constante exposée est traduite.
 */
@DisplayName("Libellés des valeurs codées exposées (critère 1.2, ADR-0123)")
class LibellesDesValeursTest {

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");
    private final CatalogueDesLibelles catalogue = CatalogueDesLibellesParRessources.desValeurs().charger();

    @AfterEach
    void sansRequete() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static <E extends Enum<E>> List<Map.Entry<E, String>> libelles(E[] valeurs, Function<E, String> libelle) {
        return java.util.Arrays.stream(valeurs).map(valeur -> Map.entry(valeur, libelle.apply(valeur))).toList();
    }

    @Test
    @DisplayName("chaque constante exposée est déclarée en français mot pour mot, et traduite en anglais")
    void concordanceAvecLeDomaine() {
        List<Map.Entry<? extends Enum<?>, String>> exposees = new ArrayList<>();
        exposees.addAll(libelles(ProtocoleTransport.values(), ProtocoleTransport::libelle));
        exposees.addAll(libelles(FormatMessage.values(), FormatMessage::libelle));
        exposees.addAll(libelles(FamilleAppareil.values(), FamilleAppareil::libelle));
        exposees.addAll(libelles(Parametre.values(), Parametre::libelle));
        exposees.addAll(libelles(ModeCollecte.values(), ModeCollecte::libelle));
        exposees.addAll(libelles(ModeleAppareil.StatutCommercial.values(), ModeleAppareil.StatutCommercial::libelle));
        exposees.addAll(libelles(TypeQuestion.values(), TypeQuestion::libelle));

        exposees.forEach(exposee -> {
            var cle = LibellesDesValeurs.cle(exposee.getKey());
            assertThat(catalogue.traduction(cle, LangueDeLibelle.FRANCAIS)).as(cle.valeur()).contains(exposee.getValue());
            assertThat(catalogue.traduction(cle, ANGLAIS)).as(cle.valeur()).isPresent();
        });
        assertThat(catalogue.cles()).hasSize(exposees.size());
    }

    @Test
    @DisplayName("en anglais, la traduction; en français, sans requête ou sans traduction, le libellé du domaine")
    void selonLaLangueDemandee() {
        LibellesDesValeurs valeurs = new LibellesDesValeurs();
        assertThat(valeurs.libelle(FamilleAppareil.BALANCE, "Balance")).as("hors requête").isEqualTo("Balance");

        requeteEn("en-CA,en;q=0.9");
        assertThat(valeurs.libelle(FamilleAppareil.BALANCE, "Balance")).isEqualTo("Scale");
        assertThat(valeurs.libelle(ModeleAppareil.StatutCommercial.FIN_DE_VIE_ANNONCEE, "x"))
                .isEqualTo("End of life announced");
        assertThat(valeurs.libelle(LangueInconnue.HORS_FICHIER, "Hors fichier")).isEqualTo("Hors fichier");

        requeteEn("fr-CA");
        assertThat(valeurs.libelle(FamilleAppareil.BALANCE, "Balance")).isEqualTo("Balance");
    }

    private enum LangueInconnue { HORS_FICHIER }

    private static void requeteEn(String langue) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addHeader("Accept-Language", langue);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
    }
}
