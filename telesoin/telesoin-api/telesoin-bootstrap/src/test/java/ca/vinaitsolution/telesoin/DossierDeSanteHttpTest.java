package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Dossier de santé et aide à l'interprétation, par la voie HTTP.
 *
 * <p>Cet essai a deux offices. Le premier est ordinaire : vérifier que chaque adresse répond, que le
 * corps sérialisé porte ce que l'écran attend, et que les refus sortent avec le bon code.
 *
 * <p>Le second l'est moins : <strong>il parcourt la totalité des adresses des deux chantiers</strong>.
 * Une adresse qu'aucun essai ne visite est une adresse que personne n'appelle — soit elle est morte,
 * soit l'interface qui devait s'en servir n'existe pas encore. Dans les deux cas, mieux vaut le
 * savoir ici que le découvrir en production.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-sante;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Dossier de santé et aide à l'interprétation par HTTP")
class DossierDeSanteHttpTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String LOUISE = "11111111-1111-4111-8111-111111111111";
    private static final String MARGUERITE = "44444444-4444-4444-8444-444444444444";
    private static final String NATHALIE = "55555555-5555-4555-8555-555555555555";
    private static final String ROBERT = "22222222-2222-4222-8222-222222222222";

    @Autowired
    private TestRestTemplate client;

    private HttpHeaders entetes(String utilisateur, String etablissement, String roles) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", utilisateur);
        entetes.set("X-Telesoin-Etablissement", etablissement);
        entetes.set("X-Telesoin-Roles", roles);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private HttpHeaders infirmiere() {
        return entetes("inf.tremblay", "SQ-CN", "ROLE_TS_INTERVENANT");
    }

    private HttpHeaders pilote() {
        return entetes("pilote.clinique", "SQ-CN", "ROLE_TS_PILOTAGE");
    }

    private HttpHeaders inscription() {
        return entetes("agent.inscription", "SQ-CN", "ROLE_TS_INSCRIPTION");
    }

    private HttpHeaders infirmiereAbitibi() {
        return entetes("inf.abitibi", "SQ-AT", "ROLE_TS_INTERVENANT");
    }

    private HttpHeaders usager(String identifiant) {
        return entetes(identifiant, "SQ-CN", "ROLE_TS_USAGER");
    }

    /** Remplace chaque « @type:CODE@ » par l'identifiant de la valeur du référentiel (FONC-T03). */
    private String resoudre(String corps) {
        java.util.regex.Matcher marqueur = java.util.regex.Pattern.compile("@([a-z-]+):([A-Z_0-9]+)@").matcher(corps);
        return marqueur.replaceAll(trouve -> valeur(trouve.group(1), trouve.group(2)));
    }

    /** Même résolution, dans le référentiel d'un autre établissement que la Capitale-Nationale. */
    private String resoudre(String corps, HttpHeaders entetes) {
        java.util.regex.Matcher marqueur = java.util.regex.Pattern.compile("@([a-z-]+):([A-Z_0-9]+)@").matcher(corps);
        return marqueur.replaceAll(trouve -> valeur(trouve.group(1), trouve.group(2), entetes));
    }

    private String valeur(String type, String code) {
        return valeur(type, code, infirmiere());
    }

    private String valeur(String type, String code, HttpHeaders entetes) {
        try {
            for (JsonNode valeur : JSON.readTree(get("/api/referentiels/" + type, entetes).getBody())) {
                if (valeur.get("code").asString().equals(code)) {
                    return valeur.get("id").asString();
                }
            }
        } catch (tools.jackson.core.JacksonException illisible) {
            throw new AssertionError(illisible);
        }
        throw new AssertionError("valeur absente du référentiel « " + type + " » : " + code);
    }

    /** La voie orale du référentiel de l'établissement (FONC-T03) : on transmet son identifiant. */
    private String voieOrale() throws Exception {
        for (JsonNode valeur : JSON.readTree(get("/api/referentiels/voie-d-administration", infirmiere()).getBody())) {
            if (valeur.get("code").asString().equals("ORALE")) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("voie orale absente du référentiel");
    }

    private ResponseEntity<String> get(String chemin, HttpHeaders entetes) {
        return client.exchange(chemin, HttpMethod.GET, new HttpEntity<>(entetes), String.class);
    }

    private ResponseEntity<String> post(String chemin, String corps, HttpHeaders entetes) {
        return client.exchange(chemin, HttpMethod.POST, new HttpEntity<>(corps, entetes),
                String.class);
    }

    private JsonNode corps(ResponseEntity<String> reponse) throws Exception {
        return JSON.readTree(reponse.getBody());
    }

    private static String hier() {
        return Instant.now().minus(Duration.ofDays(1)).toString();
    }

    // ------------------------------------------------------------------ Lecture du dossier

    @Test
    @Order(1)
    @DisplayName("le dossier de démonstration se lit d'une seule requête, tous volets servis")
    void dossierComplet() throws Exception {
        ResponseEntity<String> reponse = get("/api/usagers/" + LOUISE + "/sante", infirmiere());

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode dossier = corps(reponse);
        assertThat(dossier.get("problemes")).isNotEmpty();
        assertThat(dossier.get("medication")).isNotEmpty();
        assertThat(dossier.get("consultations")).isNotEmpty();
        assertThat(dossier.get("allergies").get("statut").get("etat").asString())
                .isEqualTo("DOCUMENTE");
        assertThat(dossier.get("allergies").get("allergies").get(0).get("criticiteLibelle").asString())
                .isEqualTo("Potentiellement fatale");
    }

    @Test
    @Order(2)
    @DisplayName("le volet allergique distingue « aucune connue » de « non documenté »")
    void statutAllergique() throws Exception {
        JsonNode nonDocumente = corps(get("/api/usagers/" + MARGUERITE + "/sante", infirmiere()));
        assertThat(nonDocumente.get("allergies").get("statut").get("etat").asString())
                .isEqualTo("NON_DOCUMENTE");
        assertThat(nonDocumente.get("allergies").get("statut").get("questionPosee").asBoolean())
                .isFalse();

        ResponseEntity<String> declaration = post(
                "/api/usagers/" + MARGUERITE + "/sante/allergies/aucune-connue", "", infirmiere());
        assertThat(declaration.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(corps(declaration).get("statut").get("etat").asString()).isEqualTo("AUCUNE_CONNUE");
    }

    @Test
    @Order(3)
    @DisplayName("la chronologie mêle les sources et ordonne sur la survenue clinique")
    void chronologie() throws Exception {
        ResponseEntity<String> reponse =
                get("/api/usagers/" + LOUISE + "/sante/chronologie", infirmiere());

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode entrees = corps(reponse);
        assertThat(entrees).isNotEmpty();
        assertThat(entrees.get(0).has("survenueA")).isTrue();
        assertThat(entrees.get(0).has("saisieA")).isTrue();

        Instant precedente = null;
        for (JsonNode entree : entrees) {
            Instant survenue = Instant.parse(entree.get("survenueA").asString());
            if (precedente != null) {
                assertThat(survenue).isBeforeOrEqualTo(precedente);
            }
            precedente = survenue;
        }
    }

    // ------------------------------------------------------------------ Problèmes

    @Test
    @Order(10)
    @DisplayName("un problème se consigne, se résout, et une erreur se signale sans rien effacer")
    void cycleDUnProbleme() throws Exception {
        ResponseEntity<String> consignation = post("/api/usagers/" + MARGUERITE + "/sante/problemes",
                """
                {"libelle":"Hypertension artérielle","systemeDeCodage":"CIM_10","code":"I10",
                 "constateA":"%s","precision":"Traitée depuis 2024."}
                """.formatted(hier()), infirmiere());

        assertThat(consignation.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode probleme = corps(consignation);
        assertThat(probleme.get("code").asString()).isEqualTo("I10");
        assertThat(probleme.get("actif").asBoolean()).isTrue();
        String identifiant = probleme.get("identifiant").asString();

        // Le doublon sur le code est refusé : deux problèmes actifs de même code feraient compter
        // la même personne deux fois dans une cohorte.
        ResponseEntity<String> doublon = post("/api/usagers/" + MARGUERITE + "/sante/problemes",
                """
                {"libelle":"HTA","systemeDeCodage":"CIM_10","code":"I10","constateA":"%s"}
                """.formatted(hier()), infirmiere());
        assertThat(doublon.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        ResponseEntity<String> resolution = post(
                "/api/usagers/" + MARGUERITE + "/sante/problemes/" + identifiant + "/resolution",
                "{\"resoluA\":\"" + Instant.now().toString() + "\"}", infirmiere());
        assertThat(resolution.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(corps(resolution).get("statut").asString()).isEqualTo("RESOLU");

        ResponseEntity<String> autre = post("/api/usagers/" + MARGUERITE + "/sante/problemes",
                """
                {"libelle":"Saisie fautive","constateA":"%s"}
                """.formatted(hier()), infirmiere());
        String aCorriger = corps(autre).get("identifiant").asString();

        ResponseEntity<String> erreur = post(
                "/api/usagers/" + MARGUERITE + "/sante/problemes/" + aCorriger + "/erreur",
                "{\"motif\":\"Confusion avec le dossier voisin\"}", infirmiere());
        assertThat(erreur.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(corps(erreur).get("statut").asString()).isEqualTo("ERRONE");
        assertThat(corps(erreur).get("motifDErreur").asString())
                .isEqualTo("Confusion avec le dossier voisin");
    }

    @Test
    @Order(11)
    @DisplayName("un codage donné à moitié est refusé, avec un message qui dit quoi corriger")
    void codagePartiel() throws Exception {
        ResponseEntity<String> reponse = post("/api/usagers/" + MARGUERITE + "/sante/problemes",
                """
                {"libelle":"Problème","systemeDeCodage":"CIM_10","constateA":"%s"}
                """.formatted(hier()), infirmiere());

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(corps(reponse).get("detail").asString()).contains("entier ou pas du tout");
    }

    @Test
    @Order(12)
    @DisplayName("une date de constatation dans le futur est refusée à la porte")
    void constatationFuture() {
        ResponseEntity<String> reponse = post("/api/usagers/" + MARGUERITE + "/sante/problemes",
                """
                {"libelle":"Problème","constateA":"%s"}
                """.formatted(Instant.now().plus(Duration.ofDays(1)).toString()), infirmiere());

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ------------------------------------------------------------------ Allergies

    @Test
    @Order(20)
    @DisplayName("une allergie se consigne et se révise ; le volet bascule seul à « documenté »")
    void cycleDUneAllergie() throws Exception {
        ResponseEntity<String> consignation = post("/api/usagers/" + ROBERT + "/sante/allergies",
                """
                {"substance":"Sulfamides","categorie":"@categorie-d-allergie:MEDICAMENT@",
                 "criticite":"@criticite-d-allergie:SEVERE@","reaction":"Éruption cutanée étendue."}
                """.transform(corps -> resoudre(corps, infirmiereAbitibi())), infirmiereAbitibi());

        assertThat(consignation.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode volet = corps(consignation);
        assertThat(volet.get("statut").get("etat").asString()).isEqualTo("DOCUMENTE");
        String identifiant = volet.get("allergies").get(0).get("identifiant").asString();

        ResponseEntity<String> revision = post(
                "/api/usagers/" + ROBERT + "/sante/allergies/" + identifiant + "/revision",
                """
                {"statut":"REQUALIFIEE","criticite":"@criticite-d-allergie:MODEREE@",
                 "motif":"Intolérance plutôt qu'allergie."}
                """.transform(corps -> resoudre(corps, infirmiereAbitibi())), infirmiereAbitibi());

        assertThat(revision.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(corps(revision).get("allergies").get(0).get("statut").asString())
                .isEqualTo("REQUALIFIEE");
    }

    @Test
    @Order(21)
    @DisplayName("une allergie potentiellement fatale sans réaction décrite est refusée")
    void reactionExigee() throws Exception {
        ResponseEntity<String> reponse = post("/api/usagers/" + ROBERT + "/sante/allergies",
                """
                {"substance":"Iode","categorie":"@categorie-d-allergie:MEDICAMENT@",
                 "criticite":"@criticite-d-allergie:POTENTIELLEMENT_FATALE@"}
                """.transform(corps -> resoudre(corps, infirmiereAbitibi())), infirmiereAbitibi());

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(corps(reponse).get("detail").asString()).contains("n'aide personne à juger");
    }

    @Test
    @Order(22)
    @DisplayName("l'agent d'inscription recueille une allergie et voit le volet qu'il complète")
    void inscriptionRecueille() throws Exception {
        ResponseEntity<String> reponse = post("/api/usagers/" + NATHALIE + "/sante/allergies",
                """
                {"substance":"Latex","categorie":"@categorie-d-allergie:ENVIRONNEMENT@",
                 "criticite":"@criticite-d-allergie:LEGERE@"}
                """.transform(corps -> resoudre(corps, infirmiereAbitibi())),
                entetes("agent.inscription", "SQ-AT", "ROLE_TS_INSCRIPTION"));

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(corps(reponse).get("allergies")).isNotEmpty();
    }

    // ------------------------------------------------------------------ Médication

    @Test
    @Order(30)
    @DisplayName("le répertoire propose à partir de trois caractères, et rien en deçà")
    void autocompletion() throws Exception {
        assertThat(corps(get("/api/usagers/" + LOUISE + "/sante/produits?terme=me", infirmiere())))
                .isEmpty();

        JsonNode produits =
                corps(get("/api/usagers/" + LOUISE + "/sante/produits?terme=met", infirmiere()));
        assertThat(produits).isNotEmpty();
        // « met » ramène la metformine comme le métoprolol : c'est bien ce qu'on veut, la liste
        // étant ordonnée alphabétiquement et non par une pertinence que rien ne fonderait.
        assertThat(produits).anyMatch(p -> p.get("libelle").asString().contains("Metoprolol"));
        assertThat(produits).anyMatch(p -> p.get("libelle").asString().contains("Metformine"));
        assertThat(produits.get(0).has("nomGenerique")).isTrue();
    }

    @Test
    @Order(29)
    @DisplayName("la médication de démonstration, consignée par code de voie, se relit avec le libellé du référentiel (Liquibase 055)")
    void voiesMigreesSansPerte() throws Exception {
        JsonNode dossier = corps(get("/api/usagers/" + LOUISE + "/sante", infirmiere()));
        JsonNode tiotropium = dossier.findParents("denomination").stream()
                .filter(ligne -> ligne.get("denomination").asString().startsWith("Tiotropium"))
                .findFirst().orElse(null);
        assertThat(tiotropium).as("ligne de démonstration").isNotNull();
        assertThat(tiotropium.get("voieLibelle").asString()).isEqualTo("Voie inhalée");
        assertThat(tiotropium.get("voie").asString()).matches("[0-9a-f-]{36}");
    }

    @Test
    @Order(28)
    @DisplayName("allergies, médication et consultations de démonstration se relisent avec les libellés des référentiels (Liquibase 059)")
    void listesDuDossierMigreesSansPerte() throws Exception {
        JsonNode dossier = corps(get("/api/usagers/" + LOUISE + "/sante", infirmiere()));

        JsonNode penicilline = dossier.get("allergies").get("allergies").get(0);
        assertThat(penicilline.get("substance").asString()).isEqualTo("Pénicilline");
        assertThat(penicilline.get("categorie").asString()).isEqualTo(valeur("categorie-d-allergie", "MEDICAMENT"));
        assertThat(penicilline.get("categorieLibelle").asString()).isEqualTo("Médicament");
        assertThat(penicilline.get("criticite").asString()).isEqualTo(valeur("criticite-d-allergie", "POTENTIELLEMENT_FATALE"));
        assertThat(penicilline.get("gravite").asInt()).isEqualTo(4);
        assertThat(dossier.get("allergies").get("allergies").get(1).get("criticiteLibelle").asString()).isEqualTo("Modérée");

        assertThat(dossier.get("medication").findValuesAsString("sourceLibelle")).contains("Prescription");
        assertThat(dossier.get("medication").findValuesAsString("source"))
                .contains(valeur("source-de-la-medication", "PRESCRIPTION"));

        JsonNode exacerbation = dossier.get("consultations").findParents("motif").stream()
                .filter(consultation -> consultation.get("motif").asString().startsWith("Essoufflement"))
                .findFirst().orElseThrow();
        assertThat(exacerbation.get("niveauDUrgence").asString()).isEqualTo(valeur("niveau-d-urgence", "CONSULTATION_SOUS_24H"));
        assertThat(exacerbation.get("niveauDUrgenceLibelle").asString()).isEqualTo("Consultation dans les 24 heures");
    }

    @Test
    @Order(31)
    @DisplayName("un médicament se consigne, se refuse en double, et s'arrête avec son motif")
    void cycleDUnMedicament() throws Exception {
        ResponseEntity<String> consignation = post("/api/usagers/" + MARGUERITE + "/sante/medication",
                """
                {"codeProduit":"02198765","denomination":"Ramipril","posologie":"1 capsule le matin",
                 "voie":"@VOIE_ORALE@","source":"@source-de-la-medication:PRESCRIPTION@","prescripteur":"Dre Gagnon","debutA":"%s"}
                """.formatted(hier()).replace("@VOIE_ORALE@", voieOrale()).transform(this::resoudre), infirmiere());

        assertThat(consignation.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode profil = corps(consignation);
        assertThat(profil.get(0).get("denomination").asString()).isEqualTo("Ramipril 5 mg, capsule");
        assertThat(profil.get(0).get("active").asBoolean()).isTrue();
        String identifiant = profil.get(0).get("identifiant").asString();

        ResponseEntity<String> doublon = post("/api/usagers/" + MARGUERITE + "/sante/medication",
                """
                {"codeProduit":"02198765","denomination":"Ramipril","posologie":"1 capsule",
                 "voie":"@VOIE_ORALE@","source":"@source-de-la-medication:RELEVE_PHARMACIE@","debutA":"%s"}
                """.formatted(hier()).replace("@VOIE_ORALE@", voieOrale()).transform(this::resoudre), infirmiere());
        assertThat(doublon.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(corps(doublon).get("detail").asString()).contains("dose double");

        ResponseEntity<String> arret = post(
                "/api/usagers/" + MARGUERITE + "/sante/medication/" + identifiant + "/arret",
                """
                {"finA":"%s","motif":"Toux sèche persistante."}
                """.formatted(Instant.now().toString()), infirmiere());

        assertThat(arret.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(corps(arret).get(0).get("active").asBoolean()).isFalse();
        assertThat(corps(arret).get(0).get("motifDArret").asString())
                .isEqualTo("Toux sèche persistante.");
    }

    @Test
    @Order(32)
    @DisplayName("un produit auquel la personne est allergique est refusé, puis accepté sur dérogation")
    void rapprochementAvecLesAllergies() throws Exception {
        ResponseEntity<String> refus = post("/api/usagers/" + LOUISE + "/sante/medication",
                """
                {"codeProduit":"02330044","denomination":"Pénicilline V","posologie":"1 comprimé",
                 "voie":"@VOIE_ORALE@","source":"@source-de-la-medication:PRESCRIPTION@","prescripteur":"Dre Gagnon","debutA":"%s"}
                """.formatted(hier()).replace("@VOIE_ORALE@", voieOrale()).transform(this::resoudre), infirmiere());

        assertThat(refus.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(corps(refus).get("detail").asString())
                .contains("Pénicilline").contains("dérogation");

        ResponseEntity<String> derogation = post("/api/usagers/" + LOUISE + "/sante/medication",
                """
                {"codeProduit":"02330044","denomination":"Pénicilline V","posologie":"1 comprimé",
                 "voie":"@VOIE_ORALE@","source":"@source-de-la-medication:PRESCRIPTION@","prescripteur":"Dre Gagnon","debutA":"%s",
                 "derogationAllergie":"Désensibilisation supervisée en allergologie."}
                """.formatted(hier()).replace("@VOIE_ORALE@", voieOrale()).transform(this::resoudre), infirmiere());

        assertThat(derogation.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(corps(derogation)).anyMatch(ligne -> ligne.get("derogee").asBoolean());
    }

    @Test
    @Order(33)
    @DisplayName("un prescripteur sur une ligne déclarée par l'usager est refusé")
    void prescripteurHorsPrescription() throws Exception {
        ResponseEntity<String> reponse = post("/api/usagers/" + MARGUERITE + "/sante/medication",
                """
                {"denomination":"Vitamine D","posologie":"1000 UI par jour","voie":"@VOIE_ORALE@",
                 "source":"@source-de-la-medication:DECLARATION_USAGER@","prescripteur":"Dre Gagnon","debutA":"%s"}
                """.formatted(hier()).replace("@VOIE_ORALE@", voieOrale()).transform(this::resoudre), infirmiere());

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(corps(reponse).get("detail").asString()).contains("apparence d'une ordonnance");
    }

    // ------------------------------------------------------------------ Consultations

    @Test
    @Order(40)
    @DisplayName("une consultation se consigne, se clôt en figeant le contexte, et se rectifie")
    void cycleDUneConsultation() throws Exception {
        ResponseEntity<String> consignation = post(
                "/api/usagers/" + LOUISE + "/sante/consultations",
                """
                {"type":"@type-de-consultation:VISITE_A_DOMICILE@","motif":"Contrôle de l'exacerbation","realiseeA":"%s",
                 "signesVitaux":{"temperature":37.4,"voieDeTemperature":"@voie-de-temperature:AXILLAIRE@",
                                 "tensionSystolique":132,"tensionDiastolique":78,"saturation":93},
                 "referentielCode":"MPOC-EXACERB","referentielTitre":"Exacerbation de MPOC",
                 "referentielVersion":4}
                """.formatted(hier()).transform(this::resoudre), infirmiere());

        assertThat(consignation.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode ouverte = corps(consignation);
        assertThat(ouverte.get("statut").asString()).isEqualTo("EN_COURS");
        assertThat(ouverte.get("problemesFiges")).isEmpty();
        assertThat(ouverte.get("signesVitaux").get("lignes").toString()).contains("axillaire");
        String identifiant = ouverte.get("identifiant").asString();

        ResponseEntity<String> cloture = post(
                "/api/usagers/" + LOUISE + "/sante/consultations/" + identifiant + "/cloture",
                """
                {"constat":"Amélioration nette ; saturation remontée à 93 %.",
                 "niveauDUrgence":"@niveau-d-urgence:SURVEILLANCE@"}
                """.transform(this::resoudre), infirmiere());

        assertThat(cloture.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode close = corps(cloture);
        assertThat(close.get("statut").asString()).isEqualTo("CLOSE");
        assertThat(close.get("faitFoi").asBoolean()).isTrue();
        assertThat(close.get("problemesFiges")).isNotEmpty();
        assertThat(close.get("allergiesFigees").toString()).contains("Pénicilline");

        ResponseEntity<String> rectification = post(
                "/api/usagers/" + LOUISE + "/sante/consultations",
                """
                {"type":"@type-de-consultation:VISITE_A_DOMICILE@","motif":"Contrôle de l'exacerbation (rectifié)",
                 "realiseeA":"%s","consultationRectifiee":"%s"}
                """.formatted(hier(), identifiant).transform(this::resoudre), infirmiere());

        assertThat(rectification.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(corps(rectification).get("consultationRectifiee").asString())
                .isEqualTo(identifiant);
    }

    @Test
    @Order(41)
    @DisplayName("une température sans voie de mesure est refusée")
    void temperatureSansVoie() throws Exception {
        ResponseEntity<String> reponse = post("/api/usagers/" + LOUISE + "/sante/consultations",
                """
                {"type":"@type-de-consultation:APPEL_DE_SUIVI@","motif":"Suivi","realiseeA":"%s",
                 "signesVitaux":{"temperature":38.2}}
                """.formatted(hier()).transform(this::resoudre), infirmiere());

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(corps(reponse).get("detail").asString()).contains("voie de mesure");
    }

    @Test
    @Order(42)
    @DisplayName("un niveau d'urgence élevé sans suite décidée est refusé")
    void urgenceSansSuite() throws Exception {
        ResponseEntity<String> consignation = post("/api/usagers/" + LOUISE + "/sante/consultations",
                """
                {"type":"@type-de-consultation:APPEL_URGENT@","motif":"Douleur thoracique","realiseeA":"%s"}
                """.formatted(hier()).transform(this::resoudre), infirmiere());
        String identifiant = corps(consignation).get("identifiant").asString();

        ResponseEntity<String> reponse = post(
                "/api/usagers/" + LOUISE + "/sante/consultations/" + identifiant + "/cloture",
                resoudre("{\"constat\":\"Douleur atypique\",\"niveauDUrgence\":\"@niveau-d-urgence:CONSULTATION_IMMEDIATE@\"}"),
                infirmiere());

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(corps(reponse).get("detail").asString()).contains("alarme sans rien engager");
    }

    // ------------------------------------------------------------------ Habilitations

    @Test
    @Order(50)
    @DisplayName("le pilotage clinique lit le dossier et n'y écrit rien")
    void pilotageLitSansEcrire() {
        assertThat(get("/api/usagers/" + LOUISE + "/sante", pilote()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(post("/api/usagers/" + LOUISE + "/sante/problemes",
                "{\"libelle\":\"P\",\"constateA\":\"" + hier() + "\"}", pilote()).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Order(51)
    @DisplayName("le dossier d'un autre établissement est invisible, et ses écritures refusées")
    void cloisonnement() throws Exception {
        JsonNode vuDAilleurs = corps(get("/api/usagers/" + LOUISE + "/sante", infirmiereAbitibi()));
        assertThat(vuDAilleurs.get("problemes")).isEmpty();
        assertThat(vuDAilleurs.get("medication")).isEmpty();
        assertThat(vuDAilleurs.get("consultations")).isEmpty();
        assertThat(vuDAilleurs.get("allergies").get("allergies")).isEmpty();
    }

    @Test
    @Order(52)
    @DisplayName("le magasinier n'atteint pas le dossier de santé")
    void magasinierExclu() {
        HttpHeaders magasinier = entetes("magasinier", "SQ-CN", "ROLE_TS_PARC");
        assertThat(get("/api/usagers/" + LOUISE + "/sante", magasinier).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    // ------------------------------------------------------------------ Espace de l'usager

    @Test
    @Order(60)
    @DisplayName("l'usager lit sa propre santé, en lecture seule")
    void maSante() throws Exception {
        ResponseEntity<String> reponse =
                get("/api/espace-usager/" + LOUISE + "/sante", usager(LOUISE));

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode maSante = corps(reponse);
        assertThat(maSante.get("problemes")).isNotEmpty();
        assertThat(maSante.get("allergies").get("allergies")).isNotEmpty();

        // Aucune adresse d'écriture n'existe dans son espace : le téléphone d'une personne suivie
        // n'est pas le lieu où l'on consigne un diagnostic.
        assertThat(post("/api/espace-usager/" + LOUISE + "/sante", "{}", usager(LOUISE))
                .getStatusCode()).isIn(HttpStatus.METHOD_NOT_ALLOWED, HttpStatus.FORBIDDEN);
    }

    @Test
    @Order(61)
    @DisplayName("un usager ne lit pas la santé d'un autre")
    void usagerCloisonne() {
        assertThat(get("/api/espace-usager/" + MARGUERITE + "/sante", usager(LOUISE))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    // ------------------------------------------------------------------ Aide à l'interprétation

    @Test
    @Order(70)
    @DisplayName("le consentement se consulte et se consigne, des deux côtés")
    void consentementALAide() throws Exception {
        JsonNode decision =
                corps(get("/api/usagers/" + LOUISE + "/consentement-aide", infirmiere()));
        assertThat(decision.get("sollicite").asBoolean()).isTrue();
        assertThat(decision.get("accorde").asBoolean()).isTrue();
        assertThat(decision.get("redacteurConfigure").asString()).contains("Règles locales");
        assertThat(decision.get("redacteurTransmetHorsDuParc").asBoolean()).isFalse();
        // Des règles locales ne sont pas de l'IA (ADR-0020) : le registre ne les empêche jamais.
        assertThat(decision.get("redacteurFondeSurUnModele").asBoolean()).isFalse();
        assertThat(decision.has("empechementDeLAutorisationIa")).as("absent : rien ne l'empêche").isFalse();

        // L'agent d'inscription recueille la décision : c'est le moment où la question se pose.
        ResponseEntity<String> parInscription = post(
                "/api/usagers/" + MARGUERITE + "/consentement-aide",
                """
                {"accorde":true,"autoriseLeRedacteurDistant":false,
                 "note":"Explication donnée au domicile."}
                """, inscription());
        assertThat(parInscription.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(corps(parInscription).get("lectureActuellementPossible").asBoolean()).isTrue();

        // Et l'usager la révise depuis son propre espace.
        JsonNode depuisSonEspace =
                corps(get("/api/espace-usager/" + LOUISE + "/consentement-aide", usager(LOUISE)));
        assertThat(depuisSonEspace.get("accorde").asBoolean()).isTrue();

        ResponseEntity<String> revision = post("/api/espace-usager/" + LOUISE + "/consentement-aide",
                """
                {"accorde":true,"autoriseLeRedacteurDistant":true,"note":"Je maintiens mon accord."}
                """, usager(LOUISE));
        assertThat(revision.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(corps(revision).get("recueilliPar").asString()).isEqualTo(LOUISE);
    }

    @Test
    @Order(71)
    @DisplayName("sans consentement consigné, aucune lecture n'est produite")
    void lectureRefuseeSansConsentement() throws Exception {
        ResponseEntity<String> reponse = post("/api/usagers/" + NATHALIE + "/interpretation",
                "{\"joursDeFenetre\":14}",
                entetes("inf.abitibi", "SQ-AT", "ROLE_TS_INTERVENANT"));

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(corps(reponse).get("detail").asString()).contains("refusé l'aide automatisée");
    }

    @Test
    @Order(72)
    @DisplayName("une lecture se demande, se lit, se statue, et sa suite ouvre une tâche")
    void cycleDUneSynthese() throws Exception {
        ResponseEntity<String> demande = post("/api/usagers/" + LOUISE + "/interpretation",
                """
                {"joursDeFenetre":14,"motif":"Essoufflement rapporté par sa fille."}
                """, infirmiere());

        assertThat(demande.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode synthese = corps(demande);
        assertThat(synthese.get("signature").asString()).contains("Règles locales");
        assertThat(synthese.get("statuee").asBoolean()).isFalse();
        assertThat(synthese.get("opposable").asBoolean()).isFalse();
        assertThat(synthese.get("sourcesLues").asInt()).isPositive();
        String identifiant = synthese.get("identifiant").asString();

        // Le dossier de santé nourrit la lecture : la synthèse a vu les problèmes actifs.
        assertThat(synthese.get("declencheur").asString()).contains("soignante");

        assertThat(corps(get("/api/usagers/" + LOUISE + "/interpretations", infirmiere())))
                .isNotEmpty();
        assertThat(corps(get("/api/interpretations/" + identifiant, infirmiere()))
                .get("identifiant").asString()).isEqualTo(identifiant);

        JsonNode file = corps(get("/api/interpretations/en-attente?limite=5", infirmiere()));
        assertThat(file).isNotEmpty();

        // Aucune tâche ne s'ouvre depuis une lecture que personne n'a relue.
        assertThat(post("/api/interpretations/" + identifiant + "/recommandations/0/retenir", "",
                infirmiere()).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        ResponseEntity<String> revue = post("/api/interpretations/" + identifiant + "/revue",
                "{\"statut\":\"VALIDEE\"}", infirmiere());
        assertThat(revue.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(corps(revue).get("opposable").asBoolean()).isTrue();
        assertThat(corps(revue).get("revue").get("auteur").asString()).isEqualTo("inf.tremblay");

        ResponseEntity<String> retenue = post(
                "/api/interpretations/" + identifiant + "/recommandations/0/retenir", "",
                infirmiere());
        assertThat(retenue.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(corps(retenue).get("dejaOuverte").asBoolean()).isFalse();
        assertThat(corps(retenue).get("libelle").asString()).isNotBlank();

        // Retenue deux fois, elle n'ouvre qu'une tâche.
        assertThat(corps(post("/api/interpretations/" + identifiant + "/recommandations/0/retenir",
                "", infirmiere())).get("dejaOuverte").asBoolean()).isTrue();
    }

    @Test
    @Order(73)
    @DisplayName("le pilotage clinique lit les synthèses et n'en provoque aucune")
    void pilotageLitLesSyntheses() {
        assertThat(get("/api/usagers/" + LOUISE + "/interpretations", pilote()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(get("/api/interpretations/en-attente", pilote()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(post("/api/usagers/" + LOUISE + "/interpretation", "{}", pilote())
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Order(74)
    @DisplayName("l'usager demande son rapport de santé et ne le voit qu'après relecture")
    void rapportDeSante() throws Exception {
        // Les rapports déjà relus sont vides : la synthèse validée plus haut l'a été à la demande
        // d'une soignante, et celle-ci demeure visible — l'extrait ne dépend que de la revue.
        JsonNode avant =
                corps(get("/api/espace-usager/" + LOUISE + "/rapport-de-sante", usager(LOUISE)));
        int dejaRelus = avant.size();

        ResponseEntity<String> demande = post(
                "/api/espace-usager/" + LOUISE + "/rapport-de-sante", "", usager(LOUISE));
        assertThat(demande.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(corps(demande).get("message").asString()).contains("après relecture");
        String identifiant = corps(demande).get("identifiant").asString();

        assertThat(corps(get("/api/espace-usager/" + LOUISE + "/rapport-de-sante", usager(LOUISE))))
                .hasSize(dejaRelus);

        post("/api/interpretations/" + identifiant + "/revue",
                "{\"statut\":\"CORRIGEE\",\"commentaire\":\"À revoir au prochain appel.\"}",
                infirmiere());

        JsonNode apres =
                corps(get("/api/espace-usager/" + LOUISE + "/rapport-de-sante", usager(LOUISE)));
        assertThat(apres).hasSize(dejaRelus + 1);
        JsonNode rapport = apres.get(0);
        assertThat(rapport.get("reluPar").asString()).isEqualTo("inf.tremblay");
        assertThat(rapport.has("resume")).isTrue();
        // Les pistes cliniques ne sortent jamais vers l'usager.
        assertThat(rapport.has("pistes")).isFalse();
    }
}
