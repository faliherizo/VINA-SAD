package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes;
import ca.vinaitsolution.telesoin.application.journal.ConsulterUtilisation;
import ca.vinaitsolution.telesoin.application.journal.VerifierLIntegriteDuJournal;
import ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.VuesDuDossierDeSante;
import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.PhraseRedigee;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.CatalogueDesLibellesParRessources;
import ca.vinaitsolution.telesoin.infrastructure.web.ValeursCodeesDesVues.PhraseDeVue;
import ca.vinaitsolution.telesoin.infrastructure.web.ValeursCodeesDesVues.ValeurCodee;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
        assertThat(lire(acte()).get("libelle").asString()).isEqualTo("Consultation du dossier de santé");

        requete("fr-CA,fr;q=0.9");
        assertThat(lire(acte()).get("libelle").asString()).isEqualTo("Consultation du dossier de santé");
        assertThat(lire(entree()).get("natureLibelle").asString()).isEqualTo("Allergie");
    }

    @Test
    @DisplayName("en anglais, chaque famille est traduite, y compris dans une liste, et le code reste stable")
    void anglaisRendu() throws Exception {
        requete("en-CA,en;q=0.9");

        JsonNode acte = lire(acte());
        assertThat(acte.get("acte").asString()).isEqualTo("CONSULTER_DOSSIER_DE_SANTE");
        assertThat(acte.get("libelle").asString()).isEqualTo("Health record viewed");
        assertThat(acte.get("occurrences").asLong()).isEqualTo(3);

        JsonNode entree = lire(entree());
        assertThat(entree.get("nature").asString()).isEqualTo("ALLERGIE");
        assertThat(entree.get("natureLibelle").asString()).isEqualTo("Allergy");
        assertThat(entree.get("titre").asString()).as("le texte saisi n'est pas une valeur codée").isEqualTo("Arachide");

        assertThat(lire(new VuesDuDossierDeSante.VueStatutAllergique("AUCUNE_CONNUE", "Aucune allergie connue", true,
                null, "infirmiere")).get("libelle").asString()).isEqualTo("No known allergies");
        assertThat(lire(usager("FICHIER", "Import de fichier")).get("libelleSource").asString())
                .isEqualTo("File import");

        JsonNode liste = json.readTree(json.writeValueAsString(List.of(acte(), acte())));
        assertThat(liste.get(1).get("libelle").asString()).isEqualTo("Health record viewed");
    }

    @Test
    @DisplayName("un code inconnu ou absent, ou un libellé absent, laisse la vue telle que rédigée")
    void repliSurLeFrancais() throws Exception {
        requete("en");

        assertThat(lire(usager("SOURCE_RETIREE", "Ancienne source")).get("libelleSource").asString())
                .isEqualTo("Ancienne source");
        assertThat(lire(usager(null, "Sans code")).get("libelleSource").asString()).isEqualTo("Sans code");
        assertThat(lire(usager("FICHIER", null)).get("libelleSource").isNull()).isTrue();
    }

    @Test
    @DisplayName("une ligne du registre dont la vue n'a pas la propriété nommée ne change rien à la vue")
    void ligneSansPropriete() throws Exception {
        requete("en");
        ObjectMapper partiel = JsonMapper.builder().addModule(new ValeursCodeesDesVues(new LibellesDesValeurs(),
                List.of(new ValeurCodee(VueSansCode.class, "origine", "libelleOrigine", OrigineTache.class),
                        new ValeurCodee(VueSansLibelle.class, "origine", "libelleOrigine", OrigineTache.class)),
                List.of(new PhraseDeVue(VueSansCode.class, "libelleOrigine", "phrase"),
                        new PhraseDeVue(VueSansLibelle.class, "texte", "origine"))))
                .build();

        assertThat(partiel.writeValueAsString(new VueSansCode("Dérivée d'une alerte")))
                .isEqualTo("{\"libelleOrigine\":\"Dérivée d'une alerte\"}");
        assertThat(partiel.writeValueAsString(new VueSansLibelle("ALERTE"))).isEqualTo("{\"origine\":\"ALERTE\"}");
    }

    @Test
    @DisplayName("journal, portées d'échange et doublons : traduits; une portée se reconnaît à son code de scope")
    void autresVues() throws Exception {
        requete("en");

        assertThat(lire(new VerifierLIntegriteDuJournal.VueRupture(4, "FIN_TRONQUEE",
                "Les dernières entrées du journal manquent.", null)).get("libelleMotif").asString())
                .isEqualTo("The last entries of the log are missing.");
        assertThat(lire(new AdministrerLesClientsExternes.VueScope("telesoin.services.declarer",
                "Déclarer les services rendus sous mandat")).get("libelle").asString())
                .isEqualTo("Declare services rendered under a mandate");
        assertThat(lire(new AdministrerLesClientsExternes.VueScope("SERVICES_DECLARER", "Déclarer"))
                .get("libelle").asString()).as("le nom de la constante n'est pas un code de scope").isEqualTo("Déclarer");
        JsonNode decision = lire(new GererLesDoublonsDUsagers.VueDecision("FUSIONNE", "Fusionné", null, "pilote",
                null));
        assertThat(decision.get("libelle").asString()).isEqualTo("Merged");
    }

    @Test
    @DisplayName("un titre composé : le français mot pour mot, l'anglais rempli des mêmes données, la phrase jamais écrite")
    void titresComposes() throws Exception {
        ConsulterLaChronologie.Entree resolution = composee("phrase.chronologie.resolution", "probleme", "Pneumonie");

        JsonNode francais = lire(resolution);
        assertThat(francais.get("titre").asString()).isEqualTo("Résolution — Pneumonie");
        assertThat(francais.has("titreRedige")).as("contrat d'API inchangé").isFalse();

        requete("en");
        assertThat(lire(resolution).get("titre").asString()).isEqualTo("Resolution — Pneumonie");
        assertThat(lire(composee("phrase.chronologie.arret", "medicament", "Metoprolol")).get("titre").asString())
                .isEqualTo("Stop — Metoprolol");
        assertThat(lire(entree()).get("titre").asString()).as("un titre qui est une donnée").isEqualTo("Arachide");
        assertThat(lire(entree()).has("titreRedige")).isFalse();

        ConsulterLaChronologie.Entree inconnue = new ConsulterLaChronologie.Entree("p-1",
                ConsulterLaChronologie.Nature.PROBLEME, "Problème de santé", "Gabarit retiré — x", null, null, null,
                "medecin", PhraseRedigee.de("phrase.essai.retiree", "Gabarit retiré — {{x}}", "x", "x"));
        assertThat(lire(inconnue).get("titre").asString()).as("repli sur le français").isEqualTo("Gabarit retiré — x");
    }

    @Test
    @DisplayName("chaque ligne du registre nomme des propriétés de la vue, et chaque valeur a sa clé fr et en")
    void registreComplet() {
        CatalogueDesLibelles catalogue = CatalogueDesLibellesParRessources.desValeurs().charger();
        assertThat(ValeursCodeesDesVues.VALEURS).hasSize(66);

        ValeursCodeesDesVues.VALEURS.forEach(valeur -> {
            assertThat(composantes(valeur.vue())).as(valeur.vue().getName()).contains(valeur.code(), valeur.libelle());
            Arrays.stream(valeur.enumeration().getEnumConstants()).forEach(constante -> {
                var cle = LibellesDesValeurs.cle(constante);
                assertThat(catalogue.traduction(cle, LangueDeLibelle.FRANCAIS)).as(cle.valeur()).isPresent();
                assertThat(catalogue.traduction(cle, ANGLAIS)).as(cle.valeur()).isPresent();
            });
        });
        ValeursCodeesDesVues.PHRASES.forEach(phrase -> assertThat(composantes(phrase.vue())).as(phrase.vue().getName())
                .contains(phrase.texte(), phrase.phrase()));
    }

    @Test
    @DisplayName("deux énumérations distinctes du registre n'ont jamais la même famille de clés")
    void famillesDistinctes() {
        Map<String, List<String>> parFamille = ValeursCodeesDesVues.VALEURS.stream()
                .map(ValeurCodee::enumeration).distinct()
                .collect(Collectors.groupingBy(enumeration -> famille(enumeration.getEnumConstants()[0]),
                        Collectors.mapping(Class::getName, Collectors.toList())));

        assertThat(parFamille.values()).allSatisfy(enumerations -> assertThat(enumerations).hasSize(1));
    }

    @Test
    @DisplayName("les titres composés de la chronologie sont déclarés en français mot pour mot, et traduits")
    void gabaritsDesTitres() {
        CatalogueDesLibelles catalogue = CatalogueDesLibellesParRessources.desValeurs().charger();

        ConsulterLaChronologie.TITRES_COMPOSES.forEach((cle, gabarit) -> {
            assertThat(catalogue.traduction(new CleDeLibelle(cle), LangueDeLibelle.FRANCAIS)).as(cle).contains(gabarit);
            assertThat(catalogue.traduction(new CleDeLibelle(cle), ANGLAIS)).as(cle).isPresent();
        });
    }

    private static List<String> composantes(Class<? extends Record> vue) {
        return Arrays.stream(vue.getRecordComponents()).map(composante -> composante.getName()).toList();
    }

    private static String famille(Enum<?> constante) {
        String cle = LibellesDesValeurs.cle(constante).valeur();
        return cle.substring(0, cle.lastIndexOf('.'));
    }

    private static ConsulterLaChronologie.Entree composee(String cle, String parametre, String valeur) {
        PhraseRedigee titre = PhraseRedigee.de(cle, ConsulterLaChronologie.TITRES_COMPOSES.get(cle), parametre, valeur);
        return new ConsulterLaChronologie.Entree("p-1", ConsulterLaChronologie.Nature.PROBLEME, "Problème de santé",
                titre.enFrancais(), null, null, null, "medecin", titre);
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
