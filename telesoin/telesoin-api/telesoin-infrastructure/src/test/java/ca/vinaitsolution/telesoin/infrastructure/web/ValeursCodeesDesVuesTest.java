package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.journal.ConsulterUtilisation;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.VuesDuDossierDeSante;
import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.CatalogueDesLibellesParRessources;
import ca.vinaitsolution.telesoin.infrastructure.web.ValeursCodeesDesVues.ValeurCodee;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Les valeurs codées que la couche application rédige dans ses vues, rendues dans la langue de la requête (critère
 * 1.2, extension d'ADR-0123).
 *
 * <p>Ce qui est protégé : une page française garde mot pour mot le texte d'aujourd'hui; une page anglaise reçoit la
 * traduction, où que la vue soit imbriquée; un code que l'énumération ne connaît pas laisse le français; et chaque
 * valeur des familles déclarées a sa clé dans les deux langues, sans qu'une vue renommée passe inaperçue.
 */
@DisplayName("Valeurs codées des vues de la couche application (critère 1.2, ADR-0123)")
class ValeursCodeesDesVuesTest {

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");

    private final ObjectMapper json = JsonMapper.builder()
            .addModule(new ValeursCodeesDesVues(new LibellesDesValeurs())).build();

    @AfterEach
    void sansRequete() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("hors requête et en français, le libellé de la vue reste mot pour mot celui du domaine")
    void francaisIdentique() throws Exception {
        assertThat(lire(acte()).get("libelle").asText()).isEqualTo("Consultation du dossier de santé");

        requete("fr-CA,fr;q=0.9");
        assertThat(lire(acte()).get("libelle").asText()).isEqualTo("Consultation du dossier de santé");
        assertThat(lire(entree()).get("natureLibelle").asText()).isEqualTo("Allergie");
    }

    @Test
    @DisplayName("en anglais, chaque famille est traduite, y compris dans une liste, et le code reste stable")
    void anglaisRendu() throws Exception {
        requete("en-CA,en;q=0.9");

        JsonNode acte = lire(acte());
        assertThat(acte.get("acte").asText()).isEqualTo("CONSULTER_DOSSIER_DE_SANTE");
        assertThat(acte.get("libelle").asText()).isEqualTo("Health record viewed");
        assertThat(acte.get("occurrences").asLong()).isEqualTo(3);

        JsonNode entree = lire(entree());
        assertThat(entree.get("nature").asText()).isEqualTo("ALLERGIE");
        assertThat(entree.get("natureLibelle").asText()).isEqualTo("Allergy");
        assertThat(entree.get("titre").asText()).as("le texte saisi n'est pas une valeur codée").isEqualTo("Arachide");

        assertThat(lire(new VuesDuDossierDeSante.VueStatutAllergique("AUCUNE_CONNUE", "Aucune allergie connue", true,
                null, "infirmiere")).get("libelle").asText()).isEqualTo("No known allergies");
        assertThat(lire(usager("FICHIER", "Import de fichier")).get("libelleSource").asText())
                .isEqualTo("File import");

        JsonNode liste = json.readTree(json.writeValueAsString(List.of(acte(), acte())));
        assertThat(liste.get(1).get("libelle").asText()).isEqualTo("Health record viewed");
    }

    @Test
    @DisplayName("un code inconnu ou absent, ou un libellé absent, laisse la vue telle que rédigée")
    void repliSurLeFrancais() throws Exception {
        requete("en");

        assertThat(lire(usager("SOURCE_RETIREE", "Ancienne source")).get("libelleSource").asText())
                .isEqualTo("Ancienne source");
        assertThat(lire(usager(null, "Sans code")).get("libelleSource").asText()).isEqualTo("Sans code");
        assertThat(lire(usager("FICHIER", null)).get("libelleSource").isNull()).isTrue();
    }

    @Test
    @DisplayName("une ligne du registre dont la vue n'a pas la propriété nommée ne change rien à la vue")
    void ligneSansPropriete() throws Exception {
        requete("en");
        ObjectMapper partiel = JsonMapper.builder().addModule(new ValeursCodeesDesVues(new LibellesDesValeurs(),
                List.of(new ValeurCodee(VueSansCode.class, "origine", "libelleOrigine", OrigineTache.class),
                        new ValeurCodee(VueSansLibelle.class, "origine", "libelleOrigine", OrigineTache.class))))
                .build();

        assertThat(partiel.writeValueAsString(new VueSansCode("Dérivée d'une alerte")))
                .isEqualTo("{\"libelleOrigine\":\"Dérivée d'une alerte\"}");
        assertThat(partiel.writeValueAsString(new VueSansLibelle("ALERTE"))).isEqualTo("{\"origine\":\"ALERTE\"}");
    }

    @Test
    @DisplayName("chaque ligne du registre nomme des propriétés de la vue, et chaque valeur a sa clé fr et en")
    void registreComplet() {
        CatalogueDesLibelles catalogue = CatalogueDesLibellesParRessources.desValeurs().charger();
        assertThat(ValeursCodeesDesVues.VALEURS).hasSize(12);

        ValeursCodeesDesVues.VALEURS.forEach(valeur -> {
            List<String> composantes = Arrays.stream(valeur.vue().getRecordComponents())
                    .map(composante -> composante.getName()).toList();
            assertThat(composantes).as(valeur.vue().getName()).contains(valeur.code(), valeur.libelle());
            Arrays.stream(valeur.enumeration().getEnumConstants()).forEach(constante -> {
                var cle = LibellesDesValeurs.cle(constante);
                assertThat(catalogue.traduction(cle, LangueDeLibelle.FRANCAIS)).as(cle.valeur()).isPresent();
                assertThat(catalogue.traduction(cle, ANGLAIS)).as(cle.valeur()).isPresent();
            });
        });
    }

    private record VueSansCode(String libelleOrigine) {
    }

    private record VueSansLibelle(String origine) {
    }

    private JsonNode lire(Object vue) throws Exception {
        return json.readTree(json.writeValueAsString(vue));
    }

    private static ConsulterUtilisation.LigneActe acte() {
        return new ConsulterUtilisation.LigneActe("CONSULTER_DOSSIER_DE_SANTE", "Consultation du dossier de santé",
                true, 3);
    }

    private static ConsulterLaChronologie.Entree entree() {
        return new ConsulterLaChronologie.Entree("a-1", ConsulterLaChronologie.Nature.ALLERGIE, "Allergie", "Arachide",
                null, null, null, "infirmiere");
    }

    private static GererLesUsagers.VueUsager usager(String source, String libelleSource) {
        return new GererLesUsagers.VueUsager("u-1", "TREM12345678", "TREM 1234 5678", "Tremblay", "Rose",
                "Rose Tremblay", null, null, null, source, libelleSource, null, null);
    }

    private static void requete(String langue) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addHeader("Accept-Language", langue);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
    }
}
