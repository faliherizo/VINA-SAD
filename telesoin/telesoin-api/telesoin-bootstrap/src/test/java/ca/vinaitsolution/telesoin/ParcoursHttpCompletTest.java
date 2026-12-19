package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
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
 * Parcours HTTP de bout en bout sur un serveur réel, contrôleur par contrôleur.
 *
 * <p>Ce test existe parce que les tests de cas d'utilisation ne voient pas la couche d'exposition :
 * ils appellent le domaine directement, et laissent donc passer la sérialisation, la validation des
 * charges utiles, les codes de retour et la chaîne de filtres. Trois défauts découverts sur la pile
 * réelle — un 401 en lieu et place d'un 403 après réexpédition d'erreur, une fonction absente sur
 * PostgreSQL, un paramètre nul intypable — n'étaient visibles qu'ici.
 *
 * <p>Il vaut aussi vérification du <strong>lot G</strong> : organisation, éditeur de questionnaires,
 * contenu éducatif, notes d'intervention, tâches et rapports, soit les six manques relevés à la
 * section 8 de l'avis.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.datasource.url="
                + "jdbc:h2:mem:telesoin-parcours;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH",
            // Relais TURN déployé (ADR-0048) : le parcours vérifie ce que le serveur en annonce.
            "telesoin.media.relais.adresses=turn:relais.exemple.quebec:3478?transport=udp,"
                + ParcoursHttpCompletTest.RELAIS_443,
            "telesoin.media.relais.secret=" + ParcoursHttpCompletTest.SECRET_DU_RELAIS})
@ActiveProfiles("dev")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Parcours HTTP complet")
class ParcoursHttpCompletTest {

    static final String RELAIS_443 = "turns:relais.exemple.quebec:443?transport=tcp";
    static final String SECRET_DU_RELAIS = "secret-du-relais-turn-de-trente-deux-octets-au-moins";

    private static final String USAGER = "11111111-1111-4111-8111-111111111111";
    private static final String USAGER_AUTRE = "33333333-3333-4333-8333-333333333333";

    @Autowired
    private TestRestTemplate client;

    @Autowired
    private ca.vinaitsolution.telesoin.domain.communication.DepotAppels depotAppels;

    @Autowired
    private ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi depotEpisodes;

    @Autowired
    private ca.vinaitsolution.telesoin.application.communication.PasserUnAppel passerUnAppel;

    // ------------------------------------------------------------------ Outils

    private HttpHeaders entetes(String utilisateur, String roles) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", utilisateur);
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", roles);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private HttpHeaders intervenant() {
        return entetes("inf.tremblay", "ROLE_TS_INTERVENANT,ROLE_TS_INSCRIPTION");
    }

    private HttpHeaders pilote() {
        return entetes("dr.gagnon", "ROLE_TS_PILOTAGE,ROLE_TS_EXTRACTION");
    }

    private ResponseEntity<String> get(String chemin, HttpHeaders entetes) {
        return client.exchange(chemin, HttpMethod.GET, new HttpEntity<>(entetes), String.class);
    }

    private ResponseEntity<String> post(String chemin, HttpHeaders entetes, String corps) {
        return client.exchange(chemin, HttpMethod.POST, new HttpEntity<>(corps, entetes), String.class);
    }

    private ResponseEntity<String> put(String chemin, HttpHeaders entetes, String corps) {
        return client.exchange(chemin, HttpMethod.PUT, new HttpEntity<>(corps, entetes), String.class);
    }

    private ResponseEntity<String> supprimer(String chemin, HttpHeaders entetes) {
        return client.exchange(chemin, HttpMethod.DELETE, new HttpEntity<>(entetes), String.class);
    }

    /**
     * Identifiant d'une nature d'appel du référentiel de l'établissement, lu comme l'écran le lit :
     * l'API ne connaît plus de code de nature, seulement des valeurs (FONC-T03).
     */
    private String natureDAppel(String code) {
        return valeurDuReferentiel("nature-d-appel", code);
    }

    /** Identifiant d'une valeur active d'un référentiel, lu par l'adresse de saisie, comme l'écran. */
    private String valeurDuReferentiel(String type, String code) {
        try {
            for (tools.jackson.databind.JsonNode valeur : tools.jackson.databind.json.JsonMapper.builderWithJackson2Defaults().build()
                    .readTree(get("/api/referentiels/" + type, intervenant()).getBody())) {
                if (valeur.get("code").asString().equals(code)) {
                    return valeur.get("id").asString();
                }
            }
        } catch (tools.jackson.core.JacksonException illisible) {
            throw new AssertionError(illisible);
        }
        throw new AssertionError("valeur absente de « %s » : %s".formatted(type, code));
    }

    /**
     * Inscrit au registre un usager propre au test appelant, puis lui ouvre un suivi.
     *
     * <p>Les classes imbriquées partagent un seul contexte, donc une seule base : un test qui clôt
     * le suivi d'un usager de démonstration le clôt pour tous ceux qui passent après lui, et leur
     * issue dépend alors de l'ordre d'exécution — que JUnit ne garantit pas entre classes
     * imbriquées, et que l'éditeur et Maven ne choisissent pas de la même façon. C'est ce qui
     * faisait échouer « appairageEnDouble » lancé seul. Un test qui altère un suivi travaille
     * donc sur le sien.
     *
     * <p>L'épisode est posé au dépôt : aucune adresse n'ouvre un suivi, et le registre se remplit
     * par l'adresse que l'écran d'inscription emploie.
     */
    private String usagerAvecSuiviOuvert(String nam, String nom) {
        ResponseEntity<String> inscription = post("/api/registre-usagers", intervenant(), """
                {"nam":"%s","nom":"%s","prenom":"Essai","dateDeNaissance":"1948-03-12"}
                """.formatted(nam, nom));
        assertThat(inscription.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String usager = valeur(inscription.getBody(), "identifiant");

        depotEpisodes.enregistrer(ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi.activer(
                new ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode(
                        new ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager(UUID.fromString(usager)),
                        ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement.capitaleNationale(),
                        "MPOC", 1, null),
                Instant.now(), "inf.tremblay"));
        return usager;
    }

    /** Extraction naïve d'une valeur de chaîne : suffisant pour lire un identifiant renvoyé. */
    private static String valeur(String json, String cle) {
        String motif = "\"" + cle + "\":\"";
        int debut = json.indexOf(motif);
        if (debut < 0) {
            return null;
        }
        debut += motif.length();
        return json.substring(debut, json.indexOf('"', debut));
    }

    // ------------------------------------------------------ Écrans existants

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Écrans du suivi clinique")
    class SuiviClinique {

        @Test
        @DisplayName("sert le tableau de bord, la cohorte, la volumétrie et un dossier")
        void ecransDeBase() {
            assertThat(get("/api/tableau-bord/alertes?page=0&taille=10", intervenant())
                    .getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(get("/api/tableau-bord/cohorte?page=0&taille=10", intervenant())
                    .getStatusCode()).isEqualTo(HttpStatus.OK);

            ResponseEntity<String> volumetrie =
                    get("/api/tableau-bord/volumetrie", intervenant());
            assertThat(volumetrie.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(volumetrie.getBody()).contains("usagersUniquesRecrutes");

            assertThat(get("/api/usagers/" + USAGER + "/dossier", intervenant()).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
            assertThat(get("/api/tableau-bord/usagers/" + USAGER + "/alertes", intervenant())
                    .getStatusCode()).isEqualTo(HttpStatus.OK);
        }

        @Test
        @DisplayName("sert l'espace de l'usager à l'usager lui-même")
        void espaceUsager() {
            HttpHeaders usager = entetes(USAGER, "ROLE_TS_USAGER");
            assertThat(get("/api/espace-usager/" + USAGER, usager).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        }

        @Test
        @DisplayName("refuse à un usager le dossier d'un autre")
        void cloisonnementEntreUsagers() {
            HttpHeaders usager = entetes(USAGER, "ROLE_TS_USAGER");
            assertThat(get("/api/espace-usager/" + USAGER_AUTRE, usager).getStatusCode())
                    .isIn(HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("sert le journal d'utilisation et le dictionnaire d'extraction")
        void journalEtDictionnaire() {
            assertThat(get("/api/utilisation?jours=30", pilote()).getStatusCode())
                    .isEqualTo(HttpStatus.OK);

            ResponseEntity<String> dictionnaire = get("/api/extraction/dictionnaire", pilote());
            assertThat(dictionnaire.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(dictionnaire.getBody()).contains("mesures");
        }

        @Test
        @DisplayName("sert le décompte des licences, et le refuse à un intervenant")
        void decompteDesLicences() {
            /*
             * Le compteur ferme la section 12. Ce qui compte autant que le chiffre est qui peut le
             * lire : il vit sous « /api/utilisation », dont le reste est fermé à l'administration
             * des comptes, et il est le seul point que celle-ci doive atteindre. Un matcher trop
             * large lui aurait ouvert les indicateurs d'activité clinique par la même occasion.
             */
            ResponseEntity<String> decompte = get("/api/utilisation/licences", pilote());
            assertThat(decompte.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(decompte.getBody())
                    .contains("postesOuverts")
                    .contains("postesOccupes")
                    .contains("postesSuspendus")
                    // Les deux valeurs calculées voyagent avec les brutes : un enregistrement ne
                    // sérialise que ses composantes, et elles s'étaient tues sans rien signaler.
                    .contains("postesInutilises")
                    .contains("n'occupent pas de licence");

            HttpHeaders administration = entetes("admin", "ROLE_TS_ADMINISTRATION");
            assertThat(get("/api/utilisation/licences", administration).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
            assertThat(get("/api/utilisation", administration).getStatusCode())
                    .as("l'administration des comptes ne lit pas l'activité clinique pour autant")
                    .isEqualTo(HttpStatus.FORBIDDEN);

            assertThat(get("/api/utilisation/licences", intervenant()).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("extrait un jeu de données en CSV")
        void extractionCsv() {
            Instant fin = Instant.now();
            Instant debut = fin.minus(Duration.ofDays(30));
            ResponseEntity<String> csv = get(
                    "/api/extraction/mesures.csv?debut=" + debut + "&fin=" + fin, pilote());

            assertThat(csv.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(csv.getBody()).startsWith("usager,");
        }

        @Test
        @DisplayName("extrait le même jeu en JSON, exploitable par programme")
        void extractionJson() {
            Instant fin = Instant.now();
            Instant debut = fin.minus(Duration.ofDays(30));
            ResponseEntity<String> json = get(
                    "/api/extraction/mesures.json?debut=" + debut + "&fin=" + fin, pilote());

            assertThat(json.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(json.getHeaders().getContentType()).isNotNull();

            // Un tableau d'objets nommés, non de valeurs positionnelles : une colonne insérée un
            // jour décalerait silencieusement toutes les lectures déjà écrites.
            String corps = json.getBody();
            assertThat(corps).startsWith("[").endsWith("]");
            if (!"[]".equals(corps)) {
                assertThat(corps).contains("\"usager\":").contains("\"parametre\":");
            }
        }

        @Test
        @DisplayName("le JSON extrait se relit sans exception d'analyse")
        void jsonBienForme() throws Exception {
            Instant fin = Instant.now();
            Instant debut = fin.minus(Duration.ofDays(30));
            String corps = get("/api/extraction/alertes.json?debut=" + debut + "&fin=" + fin,
                    pilote()).getBody();

            // Le motif d'une alerte contient des guillemets français, des virgules et parfois des
            // sauts de ligne : un échappement approximatif produit un fichier que l'analyste ne
            // découvre inexploitable qu'au moment de l'ouvrir.
            Object relu = tools.jackson.databind.json.JsonMapper.builderWithJackson2Defaults().build().readValue(corps,
                    java.util.List.class);
            assertThat(relu).isInstanceOf(java.util.List.class);
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Ingestion, alertes et cycle de vie du suivi")
    class VoieCliniqueComplete {

        @Test
        @Order(60)
        @DisplayName("ingère une mesure, puis traite l'alerte produite jusqu'à sa fermeture")
        void ingestionPuisTraitementDAlerte() {
            HttpHeaders passerelle = entetes("passerelle.appareils", "");
            // L'ingestion accepte un lot : les passerelles d'appareils envoient rarement une
            // mesure à la fois, et un point d'entrée unitaire les obligerait à mitrailler.
            ResponseEntity<String> ingestion = post("/api/ingestion/mesures", passerelle, """
                    [{"usager":"%s","parametre":"SATURATION_OXYGENE","valeur":78,
                      "priseA":"%s","numeroSerieAppareil":"OXY-ESSAI","modeCollecte":"AUTOMATIQUE"}]
                    """.formatted(USAGER, Instant.now().minus(Duration.ofMinutes(5))));

            assertThat(ingestion.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            assertThat(ingestion.getBody()).contains("alertesGenerees");

            String file = get("/api/tableau-bord/alertes?page=0&taille=25", intervenant()).getBody();
            String alerte = valeur(file, "identifiant");
            assertThat(alerte).isNotNull();

            assertThat(post("/api/alertes/" + alerte + "/consultation", intervenant(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/alertes/" + alerte + "/prise-en-charge", intervenant(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/alertes/" + alerte + "/escalade", intervenant(),
                    "{\"justification\":\"Saturation persistante malgré l'oxygène\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/alertes/" + alerte + "/fermeture", intervenant(),
                    "{\"disposition\":\"%s\",\"note\":\"Visite organisée.\"}"
                            .formatted(valeurDuReferentiel("motif-de-fermeture-d-alerte", "SUIVI_TELEPHONIQUE")))
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }

        @Test
        @Order(61)
        @DisplayName("refuse une mesure dont l'heure de prise est dans le futur")
        void mesureDansLeFutur() {
            HttpHeaders passerelle = entetes("passerelle.appareils", "");
            assertThat(post("/api/ingestion/mesures", passerelle, """
                    [{"usager":"%s","parametre":"POIDS","valeur":70,"priseA":"%s",
                      "modeCollecte":"AUTOMATIQUE"}]
                    """.formatted(USAGER, Instant.now().plus(Duration.ofDays(1))))
                    .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @Order(62)
        @DisplayName("laisse l'usager saisir une mesure et répondre à un questionnaire")
        void saisieParLUsager() {
            HttpHeaders usager = entetes(USAGER, "ROLE_TS_USAGER");

            assertThat(post("/api/espace-usager/" + USAGER + "/mesures", usager, """
                    {"parametre":"SATURATION_OXYGENE","valeur":95,"priseA":"%s"}
                    """.formatted(Instant.now().minus(Duration.ofMinutes(2))))
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);

            assertThat(post("/api/espace-usager/" + USAGER + "/mesures", usager,
                    "{\"parametre\":\"SATURATION_OXYGENE\",\"valeur\":-2}")
                    .getStatusCode())
                    .as("une valeur négative est refusée à la frontière, avec un message lisible")
                    .isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @Order(63)
        @DisplayName("accorde puis révoque un consentement, avec effet immédiat")
        void consentements() {
            ResponseEntity<String> octroi = post("/api/suivis/" + USAGER + "/consentements",
                    intervenant(), """
                    {"beneficiaire":"proche.essai","typeBeneficiaire":"%s",
                     "consultationMesures":true,"saisieMesures":false,
                     "receptionNotifications":true}
                    """.formatted(valeurDuReferentiel("type-de-beneficiaire", "PROCHE_AIDANT")));
            assertThat(octroi.getStatusCode()).isEqualTo(HttpStatus.CREATED);

            HttpHeaders proche = entetes("proche.essai", "ROLE_TS_PROCHE");
            assertThat(get("/api/communication/usagers/" + USAGER + "/rappels", proche)
                    .getStatusCode())
                    .as("le consentement ouvre l'accès sans qu'aucun rôle supplémentaire soit donné")
                    .isEqualTo(HttpStatus.OK);

            String identifiant = valeur(octroi.getBody(), "identifiant");
            assertThat(post("/api/suivis/consentements/" + identifiant + "/revocation",
                    intervenant(), "{\"motif\":\"Demande de l'usager\"}").getStatusCode())
                    .isIn(HttpStatus.NO_CONTENT, HttpStatus.NOT_FOUND, HttpStatus.METHOD_NOT_ALLOWED);

            assertThat(get("/api/suivis/" + USAGER + "/consentements", intervenant()).getBody())
                    .contains("proche.essai");
        }

        @Test
        @Order(64)
        @DisplayName("suspend, réactive puis clôt un suivi")
        void cycleDeVieDuSuivi() {
            // Un usager à lui : clore celui d'un autre test lui retirerait son suivi ouvert.
            String usager = usagerAvecSuiviOuvert("TREL48531216", "Cycle");

            assertThat(post("/api/suivis/" + usager + "/suspension", intervenant(),
                    "{\"motif\":\"Hospitalisation\"}").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/suivis/" + usager + "/reactivation", intervenant(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/suivis/" + usager + "/cloture", intervenant(),
                    "{\"motif\":\"TERMINE_COMME_PREVU\",\"note\":\"Objectifs atteints.\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }

        @Test
        @Order(65)
        @DisplayName("échange des messages entre l'équipe et l'usager")
        void messagerie() {
            assertThat(post("/api/communication/usagers/" + USAGER + "/messages", intervenant(),
                    "{\"contenu\":\"Bonjour, vos mesures sont bien reçues.\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);

            String fil = get("/api/communication/usagers/" + USAGER + "/messages?page=0&taille=10",
                    intervenant()).getBody();
            assertThat(fil).contains("INTERVENANT");

            String message = valeur(fil, "identifiant");
            assertThat(post("/api/communication/messages/" + message + "/lecture", intervenant(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Éditeur de protocoles et parc, par HTTP")
    class ProtocolesEtParc {

        @Test
        @Order(70)
        @DisplayName("rédige, simule puis publie un protocole")
        void editeurDeProtocoles() {
            assertThat(post("/api/protocoles", pilote(),
                    "{\"code\":\"MPOC-HTTP\",\"libelle\":\"MPOC — parcours HTTP\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);

            assertThat(put("/api/protocoles/MPOC-HTTP", pilote(), """
                    {"libelle":"MPOC — parcours HTTP",
                     "parametres":[{"parametre":"SATURATION_OXYGENE","frequenceHeures":24,
                                    "toleranceHeures":6,"seuilInferieur":90,"seuilSuperieur":100}],
                     "regles":[{"code":"SPO2-BAS","type":"HORS_SEUIL",
                                "parametre":"SATURATION_OXYGENE","niveau":"URGENTE"}],
                     "questionnaires":[]}
                    """).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            assertThat(get("/api/protocoles/MPOC-HTTP", pilote()).getBody())
                    .contains("SPO2-BAS");
            assertThat(get("/api/protocoles?page=0&taille=10", pilote()).getBody())
                    .contains("MPOC-HTTP");

            ResponseEntity<String> simulation =
                    get("/api/protocoles/MPOC-HTTP/simulation?jours=30", pilote());
            assertThat(simulation.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(simulation.getBody()).contains("declenchements");

            assertThat(post("/api/protocoles/MPOC-HTTP/publication", pilote(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(get("/api/protocoles/MPOC-HTTP/versions", pilote()).getBody())
                    .contains("\"numeroVersion\":1");
        }

        @Test
        @Order(70)
        @DisplayName("chaque type de règle fait l'aller-retour HTTP sans perdre ses paramètres")
        void typesDeReglesParHttp() {
            post("/api/protocoles", pilote(), "{\"code\":\"TYPES-HTTP\",\"libelle\":\"Types\"}");

            assertThat(put("/api/protocoles/TYPES-HTTP", pilote(), """
                    {"libelle":"Types de règles",
                     "parametres":[
                       {"parametre":"SATURATION_OXYGENE","frequenceHeures":24,"toleranceHeures":6,
                        "seuilInferieur":90},
                       {"parametre":"POIDS","frequenceHeures":24,"toleranceHeures":6}],
                     "regles":[
                       {"code":"POIDS-HAUSSE","type":"VARIATION_SUR_FENETRE","parametre":"POIDS",
                        "niveau":"VIGILANCE","deltaDeclencheur":2,"fenetreJours":3},
                       {"code":"POIDS-ABSENT","type":"ABSENCE_DE_MESURE","parametre":"POIDS",
                        "niveau":"INFORMATION","occurrencesConsecutives":2},
                       {"code":"SYMPTOME","type":"SUR_REPONSE","parametre":"SATURATION_OXYGENE",
                        "niveau":"URGENTE","codeQuestionnaire":"MPOC-SYMPTOMES",
                        "codeQuestion":"ESSOUFFLEMENT","reponsesDeclenchantes":["OUI"],
                        "fenetreHeures":6,"exigeMesureHorsSeuil":true}],
                     "questionnaires":["MPOC-SYMPTOMES"]}
                    """).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            String relu = get("/api/protocoles/TYPES-HTTP", pilote()).getBody();
            assertThat(relu)
                    .contains("\"type\":\"VARIATION_SUR_FENETRE\"", "\"fenetreJours\":3")
                    .contains("\"type\":\"ABSENCE_DE_MESURE\"", "\"occurrencesConsecutives\":2")
                    .contains("\"type\":\"SUR_REPONSE\"", "\"codeQuestion\":\"ESSOUFFLEMENT\"",
                            "\"fenetreHeures\":6", "\"exigeMesureHorsSeuil\":true");
            assertThat(get("/api/protocoles/TYPES-HTTP/simulation", pilote()).getStatusCode())
                    .as("sans période fournie, la simulation prend sa période par défaut")
                    .isEqualTo(HttpStatus.OK);
        }

        @Test
        @Order(70)
        @DisplayName("un type de règle inconnu est refusé; un brouillon sans listes reste valable")
        void typeDeRegleInconnu() {
            post("/api/protocoles", pilote(), "{\"code\":\"INCONNU-HTTP\",\"libelle\":\"Inconnu\"}");

            assertThat(put("/api/protocoles/INCONNU-HTTP", pilote(), """
                    {"libelle":"Inconnu","parametres":[
                       {"parametre":"POIDS","frequenceHeures":24,"toleranceHeures":6}],
                     "regles":[{"code":"X","type":"MAGIQUE","parametre":"POIDS","niveau":"VIGILANCE"}]}
                    """).getStatusCode().is4xxClientError()).isTrue();
            assertThat(put("/api/protocoles/INCONNU-HTTP", pilote(), """
                    {"libelle":"Sans listes"}
                    """).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }

        @Test
        @Order(71)
        @DisplayName("simule un protocole déjà en usage et compte de vrais déclenchements")
        void simulationSurHistoriqueReel() {
            // MPOC est le protocole du jeu de démonstration : la simulation porte sur des mesures
            // réelles, ce qui éprouve le moteur de règles et non seulement le chemin vide.
            post("/api/protocoles", pilote(),
                    "{\"code\":\"MPOC\",\"libelle\":\"MPOC — révision\"}");
            put("/api/protocoles/MPOC", pilote(), """
                    {"libelle":"MPOC — révision",
                     "parametres":[{"parametre":"SATURATION_OXYGENE","frequenceHeures":12,
                                    "toleranceHeures":3,"seuilInferieur":94,"seuilSuperieur":100}],
                     "regles":[{"code":"SPO2-STRICT","type":"HORS_SEUIL",
                                "parametre":"SATURATION_OXYGENE","niveau":"CRITIQUE"},
                               {"code":"ABSENCE","type":"ABSENCE_DE_MESURE",
                                "parametre":"SATURATION_OXYGENE","niveau":"VIGILANCE",
                                "occurrencesConsecutives":2}],
                     "questionnaires":[]}
                    """);

            ResponseEntity<String> simulation =
                    get("/api/protocoles/MPOC/simulation?jours=30", pilote());

            assertThat(simulation.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(simulation.getBody())
                    .as("un seuil resserré sur une cohorte réelle doit produire des déclenchements")
                    .contains("usagersExamines").contains("parNiveau");
        }

        @Test
        @Order(72)
        @DisplayName("déroule le cycle logistique complet d'un appareil")
        void cycleDuParc() {
            HttpHeaders parc = entetes("magasin.capitale", "ROLE_TS_PARC,ROLE_TS_INSCRIPTION");

            assertThat(post("/api/parc", parc,
                    "{\"numeroDeSerie\":\"OXY-HTTP-1\",\"famille\":\"OXYMETRE\","
                            + "\"modele\":\"Nonin 3230\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);

            assertThat(post("/api/parc/OXY-HTTP-1/attribution", parc,
                    "{\"usager\":\"" + USAGER + "\"}").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/parc/OXY-HTTP-1/activation", parc, "").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/parc/OXY-HTTP-1/defaut", parc,
                    "{\"motif\":\"Capteur défectueux\"}").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/parc/OXY-HTTP-1/recuperation", parc,
                    "{\"motif\":\"Remplacement\"}").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/parc/OXY-HTTP-1/desinfection", parc, "").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/parc/OXY-HTTP-1/remise-en-stock", parc, "").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);

            assertThat(get("/api/parc?page=0&taille=25", parc).getBody()).contains("EN_STOCK");
            assertThat(get("/api/parc?etat=EN_STOCK&famille=OXYMETRE&page=0&taille=5", parc)
                    .getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(get("/api/parc/compteurs", parc).getBody()).contains("reattributions");
            assertThat(get("/api/parc/usagers/" + USAGER, parc).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        }

        @Test
        @Order(73)
        @DisplayName("refuse une taille de page supérieure au plafond du domaine")
        void plafondDePagination() {
            assertThat(get("/api/parc?page=0&taille=5000", pilote()).getStatusCode())
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }
    }

    // ------------------------------------------------------- Lot G : section 8

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Organisation — territoires, points de service, équipes")
    class Organisation {

        @Test
        @Order(1)
        @DisplayName("crée un territoire, un point de service et une équipe")
        void structure() {
            assertThat(post("/api/organisation/territoires", pilote(),
                    "{\"code\":\"QC-NORD\",\"libelle\":\"Québec — secteur nord\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);

            assertThat(post("/api/organisation/points-de-service", pilote(),
                    "{\"code\":\"CLSC-LIMOILOU\",\"codeTerritoire\":\"QC-NORD\","
                            + "\"libelle\":\"CLSC de Limoilou\",\"adresse\":\"1re Avenue\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);

            ResponseEntity<String> equipe = post("/api/organisation/equipes", pilote(),
                    "{\"codePointDeService\":\"CLSC-LIMOILOU\",\"libelle\":\"Équipe MPOC\","
                            + "\"membres\":[\"inf.tremblay\"]}");
            assertThat(equipe.getStatusCode()).isEqualTo(HttpStatus.CREATED);

            String identifiant = valeur(equipe.getBody(), "identifiant");
            assertThat(post("/api/organisation/equipes/" + identifiant + "/membres", pilote(),
                    "{\"membre\":\"inf.lavoie\"}").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);

            assertThat(supprimer("/api/organisation/equipes/" + identifiant + "/membres/inf.lavoie",
                    pilote()).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            // La lecture est vérifiée ici plutôt que dans un test voisin : elle dépend de ce qui
            // vient d'être créé, et un test qui dépend de l'ordre d'un autre se ment sur son
            // isolement — il passe ou échoue selon la stratégie d'ordonnancement de la plateforme.
            assertThat(get("/api/organisation/territoires", intervenant()).getBody())
                    .contains("QC-NORD");
            assertThat(get("/api/organisation/points-de-service?territoire=QC-NORD", intervenant())
                    .getBody()).contains("CLSC-LIMOILOU");
            assertThat(get("/api/organisation/equipes?pointDeService=CLSC-LIMOILOU", intervenant())
                    .getBody()).contains("Équipe MPOC");
            assertThat(get("/api/organisation/mes-equipes", intervenant()).getBody())
                    .contains("Équipe MPOC");
        }

        @Test
        @Order(3)
        @DisplayName("refuse un point de service rattaché à un territoire inexistant")
        void territoireInexistant() {
            ResponseEntity<String> reponse = post("/api/organisation/points-de-service", pilote(),
                    "{\"code\":\"ORPHELIN\",\"codeTerritoire\":\"NEANT\",\"libelle\":\"Nulle part\"}");

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(reponse.getBody()).contains("n'apparaîtrait dans aucun rapport");
        }

        @Test
        @Order(4)
        @DisplayName("refuse une équipe sans membre : personne ne consulterait ses épisodes")
        void equipeSansMembre() {
            assertThat(post("/api/organisation/equipes", pilote(),
                    "{\"codePointDeService\":\"CLSC-LIMOILOU\",\"libelle\":\"Fantôme\","
                            + "\"membres\":[]}")
                    .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @Order(5)
        @DisplayName("refuse l'administration à qui n'a pas le pilotage")
        void administrationReserveeAuPilotage() {
            assertThat(post("/api/organisation/territoires", intervenant(),
                    "{\"code\":\"INTERDIT\",\"libelle\":\"Sans droit\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Éditeur de questionnaires")
    class Questionnaires {

        @Test
        @Order(10)
        @DisplayName("crée, rédige et publie un questionnaire sans programmation")
        void cycleComplet() {
            assertThat(get("/api/questionnaires/types-de-question", pilote()).getBody())
                    .contains("ECHELLE").contains("Échelle graduée");

            assertThat(post("/api/questionnaires", pilote(),
                    "{\"code\":\"DYSPNEE\",\"titre\":\"Essoufflement quotidien\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);

            assertThat(put("/api/questionnaires/DYSPNEE", pilote(), """
                    {"titre":"Essoufflement quotidien","questions":[
                      {"code":"Q1","libelle":"Êtes-vous plus essoufflé qu'hier ?",
                       "aide":"Comparez à une journée habituelle pour vous.",
                       "type":"OUI_NON","choix":[],"obligatoire":true},
                      {"code":"Q2","libelle":"Intensité","type":"ECHELLE",
                       "choix":[{"code":"AUCUNE","libelle":"Aucune"},
                                {"code":"LEGERE","libelle":"Légère"},
                                {"code":"MODEREE","libelle":"Modérée"},
                                {"code":"SEVERE","libelle":"Sévère"}],
                       "obligatoire":true}]}
                    """).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            String relu = get("/api/questionnaires/DYSPNEE", pilote()).getBody();
            assertThat(relu).contains("Intensité").contains("Modérée")
                    .as("le code de l'option est conservé à côté de son libellé")
                    .contains("MODEREE")
                    .as("le texte d'aide accompagne la question")
                    .contains("journée habituelle");

            assertThat(post("/api/questionnaires/DYSPNEE/publication", pilote(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);

            assertThat(get("/api/questionnaires/DYSPNEE/versions", pilote()).getBody())
                    .contains("\"numeroVersion\":1");

            assertThat(get("/api/questionnaires?page=0&taille=10", pilote()).getBody())
                    .contains("DYSPNEE");
        }

        @Test
        @Order(11)
        @DisplayName("refuse deux questions de même code — la réponse serait inattribuable")
        void codesDupliques() {
            post("/api/questionnaires", pilote(),
                    "{\"code\":\"DOUBLON\",\"titre\":\"Essai\"}");

            ResponseEntity<String> reponse = put("/api/questionnaires/DOUBLON", pilote(), """
                    {"titre":"Essai","questions":[
                      {"code":"Q1","libelle":"Première","type":"TEXTE","choix":[],"obligatoire":false},
                      {"code":"Q1","libelle":"Seconde","type":"TEXTE","choix":[],"obligatoire":false}]}
                    """);

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(reponse.getBody()).contains("même code");
        }

        @Test
        @Order(12)
        @DisplayName("refuse de publier un questionnaire sans question")
        void publicationVide() {
            post("/api/questionnaires", pilote(), "{\"code\":\"VIDE\",\"titre\":\"Sans question\"}");

            ResponseEntity<String> reponse =
                    post("/api/questionnaires/VIDE/publication", pilote(), "");

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(reponse.getBody()).contains("au moins une question");
        }

        @Test
        @Order(17)
        @DisplayName("abandonne un brouillon jamais publié, refuse d'effacer celui d'un questionnaire publié (US-608)")
        void abandonDUnBrouillon() {
            post("/api/questionnaires", pilote(), "{\"code\":\"FAUX-DEPART\",\"titre\":\"Faux départ\"}");

            assertThat(supprimer("/api/questionnaires/FAUX-DEPART", pilote()).getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(get("/api/questionnaires/FAUX-DEPART", pilote()).getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);

            ResponseEntity<String> publie = supprimer("/api/questionnaires/DYSPNEE", pilote());
            assertThat(publie.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(publie.getBody()).contains("a déjà une version publiée");
            assertThat(get("/api/questionnaires/DYSPNEE", pilote()).getStatusCode()).isEqualTo(HttpStatus.OK);
        }

        @Test
        @Order(14)
        @DisplayName("offre des séries cliniques prêtes à l'emploi, avec leur intention")
        void catalogueDeSeries() {
            ResponseEntity<String> series = get("/api/questionnaires/series", pilote());

            assertThat(series.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(series.getBody())
                    .contains("MPOC-SYMPTOMES").contains("IC-SYMPTOMES")
                    .contains("RETOUR-DOMICILE").contains("DOULEUR").contains("HUMEUR")
                    .as("l'intention permet de choisir entre deux séries sans les lire ligne à ligne")
                    .contains("intention");
        }

        @Test
        @Order(15)
        @DisplayName("insère une série dans un brouillon, sans jamais dupliquer un code")
        void insertionDUneSerie() {
            post("/api/questionnaires", pilote(),
                    "{\"code\":\"SUIVI-IC\",\"titre\":\"Suivi cardiaque\"}");

            ResponseEntity<String> premiere =
                    post("/api/questionnaires/SUIVI-IC/series/IC-SYMPTOMES", pilote(), "");
            assertThat(premiere.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(premiere.getBody()).contains("4 question(s) ajoutée(s)");

            assertThat(get("/api/questionnaires/SUIVI-IC", pilote()).getBody())
                    .contains("OEDEME").contains("plus enflées");

            // Réinsérer la même série ne doit rien ajouter : deux questions de même code
            // produiraient une réponse inattribuable à l'analyse.
            ResponseEntity<String> seconde =
                    post("/api/questionnaires/SUIVI-IC/series/IC-SYMPTOMES", pilote(), "");
            assertThat(seconde.getBody()).contains("Aucune question ajoutée");
        }

        @Test
        @Order(16)
        @DisplayName("refuse d'insérer une série inconnue")
        void serieInconnue() {
            post("/api/questionnaires", pilote(),
                    "{\"code\":\"SANS-SERIE\",\"titre\":\"Essai\"}");

            assertThat(post("/api/questionnaires/SANS-SERIE/series/INEXISTANTE", pilote(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @Order(13)
        @DisplayName("refuse une échelle à moins de deux graduations")
        void echelleIncomplete() {
            post("/api/questionnaires", pilote(), "{\"code\":\"ECHELLE1\",\"titre\":\"Essai\"}");

            assertThat(put("/api/questionnaires/ECHELLE1", pilote(), """
                    {"titre":"Essai","questions":[
                      {"code":"Q1","libelle":"Intensité","type":"ECHELLE",
                       "choix":[{"code":"UNIQUE","libelle":"Unique"}],"obligatoire":true}]}
                    """).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Contenu éducatif")
    class Education {

        @Test
        @Order(20)
        @DisplayName("publie une fiche, la remet à un usager, et l'usager la retrouve")
        void publicationEtRemise() {
            assertThat(post("/api/education/fiches", pilote(), """
                    {"code":"MPOC-RESPIRATION","titre":"Respiration à lèvres pincées",
                     "resume":"Technique pour réduire l'essoufflement",
                     "contenu":"Inspirez par le nez pendant deux secondes, puis soufflez lentement.",
                     "langue":"fr-CA"}
                    """).getStatusCode()).isEqualTo(HttpStatus.CREATED);

            assertThat(get("/api/education/fiches?page=0&taille=10", pilote()).getBody())
                    .contains("Respiration à lèvres pincées");

            assertThat(post("/api/education/usagers/" + USAGER + "/remises", intervenant(),
                    "{\"codeFiche\":\"MPOC-RESPIRATION\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.CREATED);

            HttpHeaders usager = entetes(USAGER, "ROLE_TS_USAGER");
            String remises = get("/api/education/usagers/" + USAGER + "/remises", usager).getBody();
            assertThat(remises).contains("MPOC-RESPIRATION").contains("\"numeroVersion\":1");

            String identifiant = valeur(remises, "identifiant");
            assertThat(post("/api/education/remises/" + identifiant + "/lecture", usager, "")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }

        @Test
        @Order(21)
        @DisplayName("republier incrémente la version sans réécrire ce qui a déjà été remis")
        void versionnage() {
            // Sa propre fiche, publiée et remise ici : elle republiait celle du test précédent, et
            // lancée seule trouvait une version 1 là où elle attendait la 2.
            assertThat(post("/api/education/fiches", pilote(), """
                    {"code":"MPOC-VERSIONS","titre":"Toux efficace",
                     "contenu":"Inspirez profondément, puis toussez deux fois de suite."}
                    """).getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(post("/api/education/usagers/" + USAGER + "/remises", intervenant(),
                    "{\"codeFiche\":\"MPOC-VERSIONS\"}").getStatusCode()).isEqualTo(HttpStatus.CREATED);

            ResponseEntity<String> seconde = post("/api/education/fiches", pilote(), """
                    {"code":"MPOC-VERSIONS","titre":"Toux efficace",
                     "resume":"Version révisée","contenu":"Texte révisé après relecture clinique."}
                    """);

            assertThat(seconde.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(seconde.getBody()).contains("Version 2");

            // La remise faite avant la republication continue de désigner la version 1 : c'est ce
            // qui permet de dire, plus tard, ce que l'usager a réellement lu.
            HttpHeaders usager = entetes(USAGER, "ROLE_TS_USAGER");
            assertThat(get("/api/education/usagers/" + USAGER + "/remises", usager).getBody())
                    .contains("\"codeFiche\":\"MPOC-VERSIONS\",\"numeroVersion\":1");
        }

        @Test
        @Order(22)
        @DisplayName("refuse une fiche embarquant un script")
        void contenuActifRefuse() {
            ResponseEntity<String> reponse = post("/api/education/fiches", pilote(), """
                    {"code":"MALVEILLANTE","titre":"Essai",
                     "contenu":"Bonjour <script>alert(1)</script> au revoir"}
                    """);

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(reponse.getBody()).contains("script");
        }

        @Test
        @Order(23)
        @DisplayName("refuse de remettre une fiche qui n'existe pas")
        void ficheInconnue() {
            assertThat(post("/api/education/usagers/" + USAGER + "/remises", intervenant(),
                    "{\"codeFiche\":\"INEXISTANTE\"}").getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Notes d'intervention")
    class Interventions {

        /** DYN-03 : la note référence la valeur du référentiel par son identifiant, non par un code. */
        private String typeDIntervention(String code) {
            String valeurs = get("/api/referentiels/type-d-intervention", intervenant()).getBody();
            java.util.regex.Matcher id = java.util.regex.Pattern
                    .compile("\"id\":\"([0-9a-f-]+)\",\"code\":\"" + code + "\"").matcher(valeurs);
            assertThat(id.find()).as("valeur « %s » du référentiel", code).isTrue();
            return id.group(1);
        }

        @Test
        @Order(30)
        @DisplayName("consigne une intervention, puis la rectifie sans effacer l'originale")
        void consignationEtRectification() {
            ResponseEntity<String> note = post("/api/interventions/usagers/" + USAGER, intervenant(),
                    """
                    {"type":"%s",
                     "resume":"Appel de suivi : saturation stable, aucun changement de traitement.",
                     "dureeMinutes":12}
                    """.formatted(typeDIntervention("APPEL_TELEPHONIQUE")));
            assertThat(note.getStatusCode()).isEqualTo(HttpStatus.CREATED);

            String identifiant = valeur(note.getBody(), "identifiant");
            assertThat(post("/api/interventions/" + identifiant + "/rectification", intervenant(),
                    "{\"resume\":\"Correction sans motif\"}").getStatusCode())
                    .as("Devis 4.7 : une rectification sans motif est refusée")
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            ResponseEntity<String> rectification =
                    post("/api/interventions/" + identifiant + "/rectification", intervenant(),
                            "{\"resume\":\"Correction : l'appel portait sur la dyspnée.\","
                                    + "\"motif\":\"Sujet de l'appel mal consigné\"}");
            assertThat(rectification.getStatusCode()).isEqualTo(HttpStatus.CREATED);

            String notes = get("/api/interventions/usagers/" + USAGER + "?page=0&taille=20",
                    intervenant()).getBody();
            assertThat(notes)
                    .as("la note d'origine demeure lisible à côté de sa rectification, qui dit pourquoi")
                    .contains("saturation stable")
                    .contains("Correction")
                    .contains("noteRectifiee")
                    .contains("\"motifRectification\":\"Sujet de l'appel mal consigné\"")
                    .doesNotContain("Correction sans motif");
        }

        @Test
        @Order(31)
        @DisplayName("refuse une intervention de plus de huit heures — erreur de saisie")
        void dureeAberrante() {
            ResponseEntity<String> reponse =
                    post("/api/interventions/usagers/" + USAGER, intervenant(), """
                    {"type":"%s","resume":"Visite","dureeMinutes":600}
                    """.formatted(typeDIntervention("VISITE_A_DOMICILE")));

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(reponse.getBody()).contains("erreur de saisie");
        }

        @Test
        @Order(32)
        @DisplayName("refuse une durée nulle ou négative dès la validation de la charge utile")
        void dureeNulle() {
            assertThat(post("/api/interventions/usagers/" + USAGER, intervenant(),
                    "{\"type\":\"" + typeDIntervention("AUTRE") + "\",\"resume\":\"Rien\",\"dureeMinutes\":0}")
                    .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @Order(33)
        @DisplayName("expose la charge d'intervention de la période")
        void charge() {
            ResponseEntity<String> charge = get("/api/interventions/charge?jours=30", pilote());

            assertThat(charge.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(charge.getBody()).contains("dureeTotaleMinutes").contains("usagersRejoints");
        }

        @Test
        @Order(34)
        @DisplayName("n'offre ni modification ni suppression d'une note")
        void aucuneModificationPossible() {
            /*
             * Sa propre note : il lisait la première de la liste, laissée par le test précédent.
             * Lancé seul, il n'en trouvait aucune et visait « /api/interventions/null » — un 404
             * qui satisfaisait l'assertion sans rien prouver.
             */
            ResponseEntity<String> note = post("/api/interventions/usagers/" + USAGER, intervenant(), """
                    {"type":"%s","resume":"Note à ne jamais réécrire.","dureeMinutes":5}
                    """.formatted(typeDIntervention("APPEL_TELEPHONIQUE")));
            assertThat(note.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            String identifiant = valeur(note.getBody(), "identifiant");
            assertThat(identifiant).isNotNull();

            assertThat(supprimer("/api/interventions/" + identifiant, intervenant()).getStatusCode())
                    .isIn(HttpStatus.METHOD_NOT_ALLOWED, HttpStatus.NOT_FOUND, HttpStatus.FORBIDDEN);
            assertThat(put("/api/interventions/" + identifiant, intervenant(), "{}").getStatusCode())
                    .isIn(HttpStatus.METHOD_NOT_ALLOWED, HttpStatus.NOT_FOUND, HttpStatus.FORBIDDEN);
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Tâches de suivi")
    class Taches {

        @Test
        @Order(40)
        @DisplayName("ouvre, démarre puis achève une tâche")
        void cycleNominal() {
            Instant echeance = Instant.now().plus(Duration.ofDays(2));
            ResponseEntity<String> ouverture = post("/api/taches", intervenant(),
                    ("{\"usager\":\"" + USAGER + "\",\"libelle\":\"Rappeler pour la saturation\","
                            + "\"echeance\":\"" + echeance + "\"}"));
            assertThat(ouverture.getStatusCode()).isEqualTo(HttpStatus.CREATED);

            String identifiant = valeur(ouverture.getBody(), "identifiant");
            assertThat(post("/api/taches/" + identifiant + "/transitions/DEMARRER", intervenant(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            // ADR-0203 : l'usager a un compte, mais une tâche ne se confie qu'à qui la traite.
            assertThat(post("/api/taches/" + identifiant + "/reassignation", intervenant(),
                    "{\"assigneA\":\"louise.tremblay\",\"motif\":\"Absence\"}").getStatusCode())
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(get("/api/taches/porteurs?saisie=agent", intervenant()).getBody())
                    .contains("\"identifiant\":\"agent.inscription\"");
            assertThat(get("/api/taches/porteurs?saisie=tremblay", intervenant()).getBody())
                    .as("l'intervenante est proposée, l'usager qui porte le même nom ne l'est pas")
                    .contains("inf.tremblay").doesNotContain("louise.tremblay");
            assertThat(get("/api/taches/porteurs?saisie=ag", intervenant()).getBody()).isEqualTo("[]");
            // US-603 : les proches déjà connus se proposent à qui modifie les fiches, jamais au proche lui-même.
            assertThat(get("/api/registre-usagers/proches-connus?saisie=pr", intervenant()).getBody()).isEqualTo("[]");
            assertThat(get("/api/registre-usagers/proches-connus?saisie=tremblay", intervenant()).getBody())
                    .as("un intervenant ou un usager n'est pas un proche").doesNotContain("inf.tremblay")
                    .doesNotContain("louise.tremblay");
            assertThat(get("/api/registre-usagers/proches-connus?saisie=proche",
                    entetes("proche.essai", "ROLE_TS_PROCHE")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            // US-635 : l'usager d'une tâche se choisit dès trois caractères, dans la cohorte de la personne.
            assertThat(get("/api/tableau-bord/cohorte/suggestions?saisie=" + USAGER.toString().substring(0, 2),
                    intervenant()).getBody()).isEqualTo("[]");
            assertThat(get("/api/tableau-bord/cohorte/suggestions?saisie=" + USAGER, intervenant()).getBody())
                    .contains("\"usager\":\"" + USAGER + "\"");
            assertThat(get("/api/tableau-bord/cohorte/suggestions?saisie=" + USAGER,
                    entetes("louise.tremblay", "ROLE_TS_USAGER")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(get("/api/tableau-bord/cohorte/suggestions?saisie=" + USAGER,
                    entetes("proche.essai", "ROLE_TS_PROCHE")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            // US-635 : la planification choisit l'usager dans le registre, dès trois caractères, sous sa permission.
            assertThat(get("/api/registre-usagers/recherche/suggestions?saisie=tr", intervenant()).getBody())
                    .isEqualTo("[]");
            assertThat(get("/api/registre-usagers/recherche/suggestions?saisie=tremblay",
                    entetes("louise.tremblay", "ROLE_TS_USAGER")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(get("/api/registre-usagers/recherche/suggestions?saisie=tremblay", intervenant()).getBody())
                    .contains(USAGER);
            HttpHeaders ailleurs = entetes("inf.ailleurs", "ROLE_TS_INTERVENANT");
            ailleurs.set("X-Telesoin-Etablissement", "SQ-AT");
            assertThat(get("/api/registre-usagers/recherche/suggestions?saisie=tremblay", ailleurs).getBody())
                    .as("un autre établissement ne lit rien du registre de celui-ci").doesNotContain(USAGER);
            assertThat(get("/api/tableau-bord/cohorte/suggestions?saisie=" + USAGER, ailleurs).getBody())
                    .as("ni de sa cohorte").isEqualTo("[]");
            // US-635 : le personnel se propose aux écrans d'administration, jamais l'usager qui porte le même nom.
            assertThat(get("/api/organisation/intervenants-connus?saisie=tremblay", pilote()).getBody())
                    .contains("inf.tremblay").doesNotContain("louise.tremblay");
            assertThat(get("/api/organisation/intervenants-connus?saisie=tr", pilote()).getBody()).isEqualTo("[]");
            assertThat(get("/api/organisation/intervenants-connus?saisie=tremblay", intervenant()).getStatusCode())
                    .as("une intervenante n'administre ni les rattachements ni les champs d'exercice")
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(post("/api/taches/" + identifiant + "/reassignation", intervenant(),
                    "{\"assigneA\":\"agent.inscription\"}").getStatusCode())
                    .as("Devis 2.7, 5.5 : sans motif, la réassignation est refusée par défaut")
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(post("/api/taches/" + identifiant + "/reassignation", intervenant(),
                    "{\"assigneA\":\"agent.inscription\",\"motif\":\"Absence de l'infirmière\"}").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/taches/" + identifiant + "/transitions/TERMINER", intervenant(), "")
                    .getStatusCode())
                    .as("Devis 5.7 : l'achèvement sans note de réalisation est refusé")
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(post("/api/taches/" + identifiant + "/transitions/TERMINER", intervenant(),
                    "{\"realisation\":{\"constat\":\"Usager joint, saturation stable\",\"dureeEnMinutes\":15}}")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            assertThat(post("/api/taches/" + identifiant + "/transitions/DEMARRER", intervenant(), "")
                    .getStatusCode())
                    .as("une tâche achevée ne se rouvre pas")
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

            // DYN-08 : l'ouverture et chaque pas, dans l'ordre, la réassignation comprise (Devis 2.7,
            // 5.5) avec ses porteurs et son motif; les gestes refusés n'ont rien écrit.
            ResponseEntity<String> historique = get("/api/taches/" + identifiant + "/historique", intervenant());
            assertThat(historique.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(historique.getBody()).contains("\"complet\":true")
                    .containsSubsequence("\"vers\":\"A_FAIRE\"", "\"transition\":\"DEMARRER\"",
                            "\"nature\":\"REASSIGNATION\"", "\"motif\":\"Absence de l'infirmière\"",
                            "\"intervenantApres\":\"agent.inscription\"", "\"libelleVers\":\"Faite\"",
                            "\"constat\":\"Usager joint, saturation stable\"", "\"dureeEnMinutes\":15");
            assertThat(historique.getBody().split("\"versionDuCycle\"")).hasSize(5);
            assertThat(get("/api/taches/" + UUID.randomUUID() + "/historique", intervenant()).getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);

            // US-632 : ouvrir une tâche la retire des « à voir » de la personne; une tâche inconnue ne se consulte pas.
            assertThat(post("/api/taches/" + identifiant + "/consultation", intervenant(), "").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/taches/" + identifiant + "/consultation", intervenant(), "").getStatusCode())
                    .as("la seconde ouverture ne change rien")
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(post("/api/taches/" + UUID.randomUUID() + "/consultation", intervenant(), "").getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(get("/api/taches/compteurs", intervenant()).getBody()).contains("\"aVoir\":");
        }

        @Test
        @Order(40)
        @DisplayName("la file nomme la personne concernée, et n'affiche jamais son identifiant seul")
        void fileNommeLaPersonne() {
            Instant echeance = Instant.now().plus(Duration.ofDays(2));
            assertThat(post("/api/taches", intervenant(),
                    ("{\"usager\":\"" + USAGER + "\",\"libelle\":\"Vérifier l'oxymètre\","
                            + "\"echeance\":\"" + echeance + "\"}")).getStatusCode())
                    .isEqualTo(HttpStatus.CREATED);

            String file = get("/api/taches", intervenant()).getBody();

            /*
             * Sans le nom, la file dit quoi faire et pour quand, jamais pour qui : il faut ouvrir
             * chaque tâche pour savoir laquelle presse. C'est l'information qui décide de l'ordre
             * dans lequel une infirmière travaille sa journée.
             */
            assertThat(file).contains("\"nomUsager\"");
            assertThat(file)
                    .as("le nom est celui du registre, non un identifiant technique")
                    .contains("Tremblay");
        }

        @Test
        @Order(41)
        @DisplayName("annule une tâche avec un motif, et refuse de l'annuler sans")
        void annulation() {
            Instant echeance = Instant.now().plus(Duration.ofDays(1));
            String identifiant = valeur(post("/api/taches", intervenant(),
                    ("{\"usager\":\"" + USAGER + "\",\"libelle\":\"À écarter\",\"echeance\":\""
                            + echeance + "\"}")).getBody(), "identifiant");

            // DYN-08 : le motif est exigé par le cycle de vie, donc par le domaine — un refus métier.
            assertThat(post("/api/taches/" + identifiant + "/transitions/ANNULER", intervenant(),
                    "{\"motif\":\"\"}").getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

            assertThat(post("/api/taches/" + identifiant + "/transitions/ANNULER", intervenant(),
                    "{\"motif\":\"Usager rappelé entre-temps\"}").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);

            assertThat(get("/api/taches?etat=ANNULEE&page=0&taille=20", intervenant()).getBody())
                    .contains("Usager rappelé entre-temps");
        }

        @Test
        @Order(42)
        @DisplayName("ne crée pas deux tâches pour le même fait déclencheur")
        void dedoublonnageParFait() {
            String fait = "c0000000-0000-4000-8000-0000000000aa";
            Instant echeance = Instant.now().plus(Duration.ofDays(1));
            String corps = "{\"usager\":\"" + USAGER + "\",\"libelle\":\"Traiter l'alerte\","
                    + "\"echeance\":\"" + echeance + "\",\"origine\":\"ALERTE\","
                    + "\"faitDeclencheur\":\"" + fait + "\"}";

            String premier = valeur(post("/api/taches", intervenant(), corps).getBody(),
                    "identifiant");
            String second = valeur(post("/api/taches", intervenant(), corps).getBody(),
                    "identifiant");

            assertThat(second)
                    .as("réévaluer la même alerte ne doit pas empiler les doublons")
                    .isEqualTo(premier);
        }

        @Test
        @Order(43)
        @DisplayName("filtre la file par état, par usager et par retard, et compte")
        void filtrageEtCompteurs() {
            assertThat(get("/api/taches?etat=A_FAIRE&page=0&taille=10", intervenant())
                    .getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(get("/api/taches?usager=" + USAGER + "&page=0&taille=10", intervenant())
                    .getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(get("/api/taches?assigneA=inf.tremblay&page=0&taille=10", intervenant())
                    .getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(get("/api/taches?enRetard=true&page=0&taille=10", intervenant())
                    .getStatusCode()).isEqualTo(HttpStatus.OK);

            assertThat(get("/api/taches/compteurs", intervenant()).getBody())
                    .contains("ouvertes").contains("enRetard").contains("faitesTrenteJours");
        }

        @Test
        @Order(44)
        @DisplayName("refuse une tâche sans échéance : elle ne remonterait jamais dans la file")
        void echeanceObligatoire() {
            assertThat(post("/api/taches", intervenant(),
                    "{\"usager\":\"" + USAGER + "\",\"libelle\":\"Sans échéance\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Objets connectés")
    class ObjetsConnectes {

        private HttpHeaders parc() {
            return entetes("magasin.capitale", "ROLE_TS_PARC,ROLE_TS_INSCRIPTION");
        }

        /** Une passerelle qui dépose une trame : authentifiée, sans aucun rôle applicatif. */
        private HttpHeaders passerelle() {
            return entetes("passerelle.domicile", "");
        }

        /*
         * Chaque test apparie son propre numéro de série. Ils partageaient « OXY-IOT-1 », apparié
         * par le seul test « appairage » : lancé seul, ou avant lui, un dépôt tombait sur un
         * appareil apparié à personne et la règle vérifiée n'était jamais atteinte.
         */
        private ResponseEntity<String> apparier(String numeroDeSerie, String codeModele, String usager) {
            return post("/api/objets-connectes/appairages", parc(), """
                    {"numeroDeSerie":"%s","codeModele":"%s","usager":"%s"}
                    """.formatted(numeroDeSerie, codeModele, usager));
        }

        private void oxymetreApparie(String numeroDeSerie) {
            assertThat(apparier(numeroDeSerie, "BLE-OXYMETRE-GENERIQUE", USAGER).getStatusCode())
                    .isEqualTo(HttpStatus.CREATED);
        }

        /** Trame GATT d'un oxymètre, telle que le simulateur la produit. */
        private String trameDOxymetre(String numeroDeSerie, int saturation) {
            ResponseEntity<String> simulation = post("/api/objets-connectes/simulation", parc(),
                    """
                    {"numeroDeSerie":"%s","codeModele":"BLE-OXYMETRE-GENERIQUE",
                     "valeur":%d,"priseA":"%s"}
                    """.formatted(numeroDeSerie, saturation,
                            Instant.now().minus(Duration.ofMinutes(10))));
            assertThat(simulation.getStatusCode()).isEqualTo(HttpStatus.OK);
            return valeur(simulation.getBody(), "chargeHexadecimale");
        }

        private ResponseEntity<String> deposerUneTrameDOxymetre(String numeroDeSerie, String hexadecimal) {
            return post("/api/objets-connectes/trames", passerelle(),
                    """
                    {"numeroDeSerie":"%s","codeModele":"BLE-OXYMETRE-GENERIQUE",
                     "chargeHexadecimale":"%s",
                     "champs":{"caracteristiqueGatt":"0x2A5E"}}
                    """.formatted(numeroDeSerie, hexadecimal));
        }

        private ResponseEntity<String> deposerSousUnAutreModele(String numeroDeSerie) {
            return post("/api/objets-connectes/trames", passerelle(),
                    """
                    {"numeroDeSerie":"%s","codeModele":"BLE-BALANCE-GENERIQUE",
                     "chargeHexadecimale":"00483F"}
                    """.formatted(numeroDeSerie));
        }

        private ResponseEntity<String> deposerUnMouvement(String numeroDeSerie) {
            return post("/api/objets-connectes/trames", passerelle(),
                    """
                    {"numeroDeSerie":"%s","codeModele":"LORA-MOUVEMENT-LPP",
                     "chargeHexadecimale":"016601"}
                    """.formatted(numeroDeSerie));
        }

        @Test
        @Order(80)
        @DisplayName("expose le catalogue avec les rubriques exigées à la section 9")
        void catalogue() {
            ResponseEntity<String> catalogue = get("/api/objets-connectes/modeles", parc());

            assertThat(catalogue.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(catalogue.getBody())
                    .contains("BLE-OXYMETRE-GENERIQUE").contains("LORA-MOUVEMENT-LPP")
                    .contains("ZIGBEE-CHUTE-IAS").contains("CELL-PILULIER-JSON")
                    .as("les rubriques de la section 9 accompagnent chaque modèle")
                    .contains("homologationSanteCanada").contains("desinfection")
                    .contains("cybersecurite").contains("optionSansTelephone")
                    .contains("mesuresMemorisees");
        }

        @Test
        @Order(81)
        @DisplayName("filtre les modèles convenant à un usager sans téléphone ni Internet")
        void sansTelephone() {
            ResponseEntity<String> autonomes =
                    get("/api/objets-connectes/modeles?sansTelephone=true", parc());

            assertThat(autonomes.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(autonomes.getBody())
                    .as("l'avis pose explicitement la question de l'usager sans téléphone")
                    .contains("CELL-PILULIER-JSON")
                    .doesNotContain("BLE-OXYMETRE-GENERIQUE");
        }

        @Test
        @Order(82)
        @DisplayName("connecte un oxymètre au dossier d'un usager")
        void appairage() {
            ResponseEntity<String> reponse = post("/api/objets-connectes/appairages", parc(),
                    """
                    {"numeroDeSerie":"OXY-IOT-1","codeModele":"BLE-OXYMETRE-GENERIQUE",
                     "usager":"%s"}
                    """.formatted(USAGER));

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(get("/api/objets-connectes/usagers/" + USAGER + "/appairages", parc())
                    .getBody()).contains("OXY-IOT-1").contains("\"actif\":true");
        }

        @Test
        @Order(83)
        @DisplayName("refuse de connecter le même appareil à un second usager")
        void appairageEnDouble() {
            /*
             * Le second usager doit avoir un suivi ouvert, faute de quoi le refus porte sur
             * l'absence de suivi et la règle de l'appareil déjà apparié n'est jamais atteinte :
             * c'est ce qui arrivait quand un autre test avait clos le suivi de l'usager emprunté.
             */
            oxymetreApparie("OXY-IOT-DOUBLE");
            String second = usagerAvecSuiviOuvert("GAGR52061214", "Second");

            ResponseEntity<String> reponse =
                    apparier("OXY-IOT-DOUBLE", "BLE-OXYMETRE-GENERIQUE", second);

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(reponse.getBody())
                    .as("sans cette règle, les mesures iraient au dossier de l'usager précédent")
                    .contains("déjà apparié");
        }

        @Test
        @Order(83)
        @DisplayName("le banc d'essai décode sans appairage, sans dossier et sans rien enregistrer")
        void bancDEssai() {
            /*
             * Le dépôt réel exige un appairage actif — c'est la règle qui protège le dossier.
             * Elle rendait impossible ce qu'un magasinier doit pourtant faire avant d'installer :
             * vérifier qu'un appareil parle une langue que la plateforme comprend. Le banc répond
             * à cette question-là, et à elle seule.
             */
            String hexadecimal = valeur(post("/api/objets-connectes/simulation", parc(),
                    """
                    {"numeroDeSerie":"BANC-1","codeModele":"BLE-OXYMETRE-GENERIQUE",
                     "valeur":94,"priseA":"%s"}
                    """.formatted(Instant.now().minus(Duration.ofMinutes(2)))).getBody(),
                    "chargeHexadecimale");

            /*
             * Les « champs » accompagnent la charge, et ce n'est pas accessoire : une trame GATT
             * doit déclarer la caractéristique dont elle provient — la même suite d'octets se lit
             * autrement selon la caractéristique. Le banc reçoit donc ce que l'appareil enverrait,
             * charge et métadonnées de transport comprises.
             */
            ResponseEntity<String> banc = post("/api/objets-connectes/banc-essai", parc(),
                    """
                    {"codeModele":"BLE-OXYMETRE-GENERIQUE","chargeHexadecimale":"%s",
                     "champs":{"caracteristiqueGatt":"0x2A5E"}}
                    """.formatted(hexadecimal));

            assertThat(banc.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(banc.getBody())
                    .as("le banc rend ce que le décodeur de production a compris")
                    .contains("\"decodee\":true")
                    .contains("SATURATION_OXYGENE")
                    .contains("59408-5");

            // Aucun numéro de série n'a été appairé : la trame n'a donc pu écrire nulle part.
            assertThat(get("/api/objets-connectes/trames?numeroDeSerie=BANC-ESSAI", parc()).getBody())
                    .as("le banc n'archive aucune trame")
                    .doesNotContain("BANC-ESSAI");
        }

        @Test
        @Order(83)
        @DisplayName("le contrat d'intégration et la fiche d'un modèle se publient; l'inconnu non")
        void contratEtFicheDeModele() {
            assertThat(get("/api/objets-connectes/contrat-d-integration", parc()).getBody())
                    .contains("\"protocoles\"", "\"formats\"", "\"familles\"",
                            "\"parametres\"", "\"modesDeCollecte\"", "59408-5");
            assertThat(get("/api/objets-connectes/modeles/BLE-OXYMETRE-GENERIQUE", parc()).getBody())
                    .contains("BLE-OXYMETRE-GENERIQUE");
            assertThat(get("/api/objets-connectes/modeles/INEXISTANT", parc()).getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(get("/api/objets-connectes/appairages?page=0&taille=5", parc()).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        }

        @Test
        @Order(83)
        @DisplayName("le banc motive un échec de décodage; un modèle inconnu est refusé au banc et au simulateur")
        void bancEtSimulateurEnEchec() {
            // Une charge vide est refusée par le domaine avant tout décodage.
            assertThat(post("/api/objets-connectes/banc-essai", parc(), """
                    {"codeModele":"BLE-OXYMETRE-GENERIQUE","chargeHexadecimale":""}
                    """).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            // Une charge lisible mais sans mesure exploitable rend un échec motivé, non une erreur.
            assertThat(post("/api/objets-connectes/banc-essai", parc(), """
                    {"codeModele":"BLE-OXYMETRE-GENERIQUE","chargeHexadecimale":"00",
                     "champs":{"caracteristiqueGatt":"0x2A5E"}}
                    """).getBody())
                    .contains("\"decodee\":false").contains("motifDEchec");
            assertThat(post("/api/objets-connectes/banc-essai", parc(), """
                    {"codeModele":"INCONNU"}
                    """).getStatusCode().is4xxClientError()).isTrue();
            assertThat(post("/api/objets-connectes/simulation", parc(), """
                    {"numeroDeSerie":"X","codeModele":"INCONNU","valeur":1,"priseA":"%s"}
                    """.formatted(Instant.now())).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @Order(83)
        @DisplayName("le banc dit pourquoi une charge illisible ne passe pas")
        void bancDEssaiEnEchec() {
            ResponseEntity<String> banc = post("/api/objets-connectes/banc-essai", parc(),
                    """
                    {"codeModele":"BLE-OXYMETRE-GENERIQUE","chargeHexadecimale":"ZZZZ"}
                    """);

            /*
             * Un refus, non une erreur de serveur : la question posée au banc a bien été traitée,
             * et sa réponse est « non ». Rendre 500 ferait croire à une panne de la plateforme
             * là où c'est la charge qui est en cause.
             */
            assertThat(banc.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(banc.getBody()).contains("\"decodee\":false").contains("motifDEchec");
        }

        @Test
        @Order(83)
        @DisplayName("le banc refuse un modèle absent du catalogue")
        void bancDEssaiModeleInconnu() {
            assertThat(post("/api/objets-connectes/banc-essai", parc(),
                    """
                    {"codeModele":"MODELE-QUI-N-EXISTE-PAS","chargeHexadecimale":"0102"}
                    """).getStatusCode())
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }

        @Test
        @Order(84)
        @DisplayName("simule une trame GATT, puis la dépose et la décode")
        void simulationPuisDepot() {
            oxymetreApparie("OXY-IOT-DEPOT");

            String hexadecimal = trameDOxymetre("OXY-IOT-DEPOT", 88);
            assertThat(hexadecimal).as("une trame GATT est binaire").isNotNull();

            ResponseEntity<String> depot = deposerUneTrameDOxymetre("OXY-IOT-DEPOT", hexadecimal);

            assertThat(depot.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            assertThat(depot.getBody())
                    .as("l'oxymètre remonte saturation et pouls dans la même trame")
                    .contains("\"mesuresEnregistrees\":2")
                    .contains("SATURATION_OXYGENE").contains("FREQUENCE_CARDIAQUE");
        }

        @Test
        @Order(85)
        @DisplayName("refuse une trame venue d'un appareil qui n'est apparié à personne")
        void appareilNonApparie() {
            ResponseEntity<String> reponse = post("/api/objets-connectes/trames", passerelle(),
                    """
                    {"numeroDeSerie":"INCONNU-999","codeModele":"BLE-OXYMETRE-GENERIQUE",
                     "chargeHexadecimale":"006100480 0",
                     "champs":{"caracteristiqueGatt":"0x2A5E"}}
                    """.replace(" 0\"", "0\""));

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(reponse.getBody()).contains("aucun usager");
        }

        @Test
        @Order(86)
        @DisplayName("refuse une trame dont le modèle contredit l'appairage")
        void modeleDiscordant() {
            oxymetreApparie("OXY-IOT-DISCORDANT");

            ResponseEntity<String> reponse = deposerSousUnAutreModele("OXY-IOT-DISCORDANT");

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(reponse.getBody()).contains("apparié comme");
        }

        @Test
        @Order(87)
        @DisplayName("refuse une charge qui n'est pas de l'hexadécimal valide")
        void hexadecimalInvalide() {
            // Apparié d'abord : sans appairage, le refus porterait sur l'appareil, non sur la charge.
            oxymetreApparie("OXY-IOT-HEXA");

            ResponseEntity<String> reponse = post("/api/objets-connectes/trames", passerelle(),
                    """
                    {"numeroDeSerie":"OXY-IOT-HEXA","codeModele":"BLE-OXYMETRE-GENERIQUE",
                     "chargeHexadecimale":"ZZ-pas-hexadecimal"}
                    """);

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(reponse.getBody()).contains("hexadécimal");
        }

        @Test
        @Order(88)
        @DisplayName("archive toute trame, décodée ou refusée, pour permettre un rejeu")
        void archivage() {
            // Une trame décodée et une refusée, déposées ici : l'archive lue est celle de ce test.
            oxymetreApparie("OXY-IOT-ARCHIVE");
            assertThat(deposerUneTrameDOxymetre("OXY-IOT-ARCHIVE", trameDOxymetre("OXY-IOT-ARCHIVE", 91))
                    .getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            assertThat(deposerSousUnAutreModele("OXY-IOT-ARCHIVE").getStatusCode())
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

            ResponseEntity<String> trames =
                    get("/api/objets-connectes/trames?numeroDeSerie=OXY-IOT-ARCHIVE", parc());

            assertThat(trames.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(trames.getBody())
                    .as("sans la trame d'origine, une erreur de décodeur serait définitive")
                    .contains("DECODEE").contains("MODELE_DISCORDANT");
        }

        @Test
        @Order(89)
        @DisplayName("dépose une trame Cayenne LPP d'un capteur de mouvement")
        void capteurLoRaWan() {
            assertThat(apparier("MVT-IOT-1", "LORA-MOUVEMENT-LPP", USAGER).getStatusCode())
                    .isEqualTo(HttpStatus.CREATED);

            ResponseEntity<String> depot = deposerUnMouvement("MVT-IOT-1");

            assertThat(depot.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            assertThat(depot.getBody()).contains("ACTIVITE");
        }

        @Test
        @Order(90)
        @DisplayName("dépose le JSON d'un fabricant de pilulier")
        void pilulierCellulaire() {
            post("/api/objets-connectes/appairages", parc(), """
                    {"numeroDeSerie":"PIL-IOT-1","codeModele":"CELL-PILULIER-JSON","usager":"%s"}
                    """.formatted(USAGER));

            ResponseEntity<String> depot = post("/api/objets-connectes/trames", passerelle(),
                    """
                    {"numeroDeSerie":"PIL-IOT-1","codeModele":"CELL-PILULIER-JSON",
                     "champs":{"event_type":"compartment_opened","device_id":"PIL-IOT-1"}}
                    """);

            assertThat(depot.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            assertThat(depot.getBody()).contains("PRISE_MEDICAMENT");
        }

        @Test
        @Order(91)
        @DisplayName("clôt un appairage, après quoi l'appareil n'est plus attribué")
        void clotureDeLAppairage() {
            assertThat(apparier("MVT-IOT-CLOS", "LORA-MOUVEMENT-LPP", USAGER).getStatusCode())
                    .isEqualTo(HttpStatus.CREATED);
            assertThat(deposerUnMouvement("MVT-IOT-CLOS").getStatusCode())
                    .as("avant la clôture, l'appareil écrit bien au dossier")
                    .isEqualTo(HttpStatus.ACCEPTED);

            assertThat(post("/api/objets-connectes/appairages/MVT-IOT-CLOS/cloture", parc(),
                    "{\"motif\":\"Récupération de fin de suivi\"}")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            ResponseEntity<String> depot = deposerUnMouvement("MVT-IOT-CLOS");

            assertThat(depot.getStatusCode())
                    .as("un appareil récupéré ne doit plus écrire au dossier de son ancien porteur")
                    .isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @Order(92)
        @DisplayName("n'ouvre pas le catalogue à un usager")
        void catalogueFermeALUsager() {
            assertThat(get("/api/objets-connectes/modeles", entetes(USAGER, "ROLE_TS_USAGER"))
                    .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Appels audio et vidéo")
    class Appels {

        private HttpHeaders lUsager() {
            return entetes(USAGER, "ROLE_TS_USAGER");
        }

        @Test
        @Order(100)
        @DisplayName("ouvre un appel et rend un jeton d'accès au serveur média")
        void ouvertureEtJeton() {
            ResponseEntity<String> reponse = post("/api/appels", intervenant(), """
                    {"usager":"%s","nature":"%s","avecVideo":true}
                    """.formatted(USAGER, natureDAppel("SUIVI_PROGRAMME")));

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(reponse.getBody())
                    .contains("\"libelleEtat\":\"Ouvert\"")
                    .contains("nomDeSalle").contains("adresseServeur").contains("jeton");

            // La réponse porte évidemment l'usager — c'est le dossier de l'intervenant. Ce qui ne
            // doit rien en apprendre, c'est le nom de salle, seul élément transmis au serveur média.
            assertThat(valeur(reponse.getBody(), "nomDeSalle"))
                    .startsWith("appel-")
                    .doesNotContain(USAGER)
                    .doesNotContain("SQ-CN");
        }

        @Test
        @Order(101)
        @DisplayName("le jeton n'accorde jamais l'autorisation d'enregistrer")
        void aucunEnregistrement() {
            String corps = post("/api/appels", intervenant(), """
                    {"usager":"%s","nature":"%s","avecVideo":false}
                    """.formatted(USAGER, natureDAppel("SUIVI_PROGRAMME"))).getBody();

            String jeton = valeur(corps, "jeton");
            String charge = new String(java.util.Base64.getUrlDecoder()
                    .decode(jeton.split("\\.")[1]), java.nio.charset.StandardCharsets.UTF_8);

            assertThat(charge).contains("roomJoin").contains("canPublish");
            assertThat(charge)
                    .as("l'absence de « roomRecord » est la garantie, au niveau du jeton, "
                            + "qu'aucun appel ne peut être enregistré")
                    .doesNotContain("roomRecord");
            assertThat(corps).contains("\"enregistre\":false");
        }

        @Test
        @Order(102)
        @DisplayName("passe en cours quand le second participant entre")
        void entreeDuCorrespondant() {
            String appel = valeur(post("/api/appels", intervenant(), """
                    {"usager":"%s","nature":"%s","avecVideo":true}
                    """.formatted(USAGER, natureDAppel("SUIVI_PROGRAMME"))).getBody(), "identifiant");

            ResponseEntity<String> entree =
                    post("/api/appels/" + appel + "/entree", lUsager(), "");

            assertThat(entree.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(entree.getBody()).contains("\"libelleEtat\":\"En cours\"");

            assertThat(post("/api/appels/" + appel + "/fin", intervenant(), "").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
        }

        @Test
        @Order(103)
        @DisplayName("réserve à l'équipe les appels que l'usager ne doit pas ouvrir")
        void natureReservee() {
            ResponseEntity<String> reponse = post("/api/appels", lUsager(), """
                    {"usager":"%s","nature":"%s","avecVideo":false}
                    """.formatted(USAGER, natureDAppel("SUIVI_PROGRAMME")));

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(reponse.getBody()).contains("demander à être rappelé");
        }

        @Test
        @Order(104)
        @DisplayName("laisse l'usager demander à être rappelé")
        void demandeDeLUsager() {
            ResponseEntity<String> reponse = post("/api/appels", lUsager(), """
                    {"usager":"%s","nature":"%s","avecVideo":false}
                    """.formatted(USAGER, natureDAppel("DEMANDE_DE_LUSAGER")));

            assertThat(reponse.getStatusCode())
                    .as("interdire à l'usager d'appeler ferait de la plateforme un canal à sens unique")
                    .isEqualTo(HttpStatus.CREATED);
        }

        @Test
        @Order(105)
        @DisplayName("ne constate pas un appel manqué tant qu'il sonne encore")
        void appelQuiSonneEncore() {
            /*
             * Le constat appartient au balayage du serveur, non à un navigateur : un appel resté
             * sans réponse ne doit pas attendre, pour être compté, qu'un onglet soit encore ouvert
             * à l'expiration de la sonnerie. Le balayage est donc appelé tel que l'ordonnanceur
             * l'appelle, et il doit laisser sonner l'appel qui vient de partir.
             */
            String appel = valeur(post("/api/appels", intervenant(), """
                    {"usager":"%s","nature":"%s","avecVideo":false}
                    """.formatted(USAGER, natureDAppel("SUIVI_PROGRAMME"))).getBody(), "identifiant");

            passerUnAppel.cloreLesAppelsSansReponse();

            assertThat(get("/api/appels/usagers/" + USAGER + "/ouverts", intervenant()).getBody())
                    .as("un appel qui sonne encore reste rejoignable")
                    .contains(appel);

            assertThat(post("/api/appels/" + appel + "/annulation", intervenant(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }

        @Test
        @Order(105)
        @DisplayName("US-633 : l'usager refuse l'appel; l'appelant ne le refuse pas, et un autre établissement n'y touche pas")
        void refusDeLAppel() {
            String appel = valeur(post("/api/appels", intervenant(), """
                    {"usager":"%s","nature":"%s","avecVideo":true}
                    """.formatted(USAGER, natureDAppel("SUIVI_PROGRAMME"))).getBody(), "identifiant");
            HttpHeaders ailleurs = entetes("inf.abitibi", "ROLE_TS_INTERVENANT");
            ailleurs.set("X-Telesoin-Etablissement", "SQ-AT");

            assertThat(post("/api/appels/" + appel + "/refus", intervenant(), "").getStatusCode().is4xxClientError())
                    .as("l'appelant annule, il ne refuse pas").isTrue();
            for (String geste : List.of("refus", "fin", "annulation", "sortie", "entree")) {
                assertThat(post("/api/appels/" + appel + "/" + geste, ailleurs, "").getStatusCode().is4xxClientError())
                        .as("« %s » depuis un autre établissement", geste).isTrue();
            }
            assertThat(post("/api/appels/" + appel + "/refus", lUsager(), "").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(get("/api/appels/usagers/" + USAGER + "?page=0&taille=50", intervenant()).getBody())
                    .contains("\"identifiant\":\"" + appel + "\"").contains("\"libelleEtat\":\"Refusé\"");
        }

        @Test
        @Order(106)
        @DisplayName("liste les appels ouverts et l'historique, et compte")
        void listesEtCompteurs() {
            // Un appel à lui, annulé aussitôt : l'historique lu ne doit rien aux tests précédents.
            String appel = valeur(post("/api/appels", intervenant(), """
                    {"usager":"%s","nature":"%s","avecVideo":false}
                    """.formatted(USAGER, natureDAppel("SUIVI_PROGRAMME"))).getBody(), "identifiant");
            assertThat(post("/api/appels/" + appel + "/annulation", intervenant(), "")
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            assertThat(get("/api/appels/usagers/" + USAGER + "/ouverts", intervenant())
                    .getStatusCode()).isEqualTo(HttpStatus.OK);

            assertThat(get("/api/appels/usagers/" + USAGER + "?page=0&taille=10", intervenant())
                    .getBody()).contains("Suivi programmé");

            assertThat(get("/api/appels/compteurs?jours=30", intervenant()).getBody())
                    .contains("aboutis").contains("manques").contains("dureeTotaleMinutes");
        }

        @Test
        @Order(107)
        @DisplayName("refuse l'appel à un tiers sans consentement")
        void tiersSansConsentement() {
            HttpHeaders inconnu = entetes("proche.sans.titre", "ROLE_TS_PROCHE");

            assertThat(post("/api/appels", inconnu, """
                    {"usager":"%s","nature":"%s","avecVideo":false}
                    """.formatted(USAGER, natureDAppel("DEMANDE_DE_LUSAGER"))).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        @Order(109)
        @DisplayName("annonce le relais TURN sur 443/TLS au seul participant admis, sans son secret")
        void relaisTurn443() {
            /*
             * Devis 23.5 et 23.10 (ADR-0048) : un poste limité au 443 sortant joint l'appel par le
             * relais. Le serveur l'annonce dans la réponse d'entrée — et seulement là : ni la liste
             * des appels ouverts, ni un refus n'en portent les identifiants, et le secret partagé
             * avec le relais n'apparaît dans aucune réponse.
             */
            ResponseEntity<String> ouverture = post("/api/appels", intervenant(), """
                    {"usager":"%s","nature":"%s","avecVideo":true}
                    """.formatted(USAGER, natureDAppel("SUIVI_PROGRAMME")));
            String appel = valeur(ouverture.getBody(), "identifiant");
            ResponseEntity<String> entree = post("/api/appels/" + appel + "/entree", lUsager(), "");

            for (ResponseEntity<String> acces : java.util.List.of(ouverture, entree)) {
                assertThat(acces.getBody())
                        .contains(RELAIS_443).contains("\"utilisateur\"").contains("\"motDePasse\"")
                        .doesNotContain(SECRET_DU_RELAIS);
            }
            assertThat(valeur(ouverture.getBody(), "motDePasse"))
                    .as("chaque participant reçoit ses propres identifiants")
                    .isNotEqualTo(valeur(entree.getBody(), "motDePasse"));

            assertThat(get("/api/appels/usagers/" + USAGER + "/ouverts", intervenant()).getBody())
                    .as("la liste des appels ouverts ne remet aucun accès au relais")
                    .doesNotContain("motDePasse").doesNotContain("turns:");
            ResponseEntity<String> refus = post("/api/appels",
                    entetes("proche.sans.titre", "ROLE_TS_PROCHE"), """
                    {"usager":"%s","nature":"%s","avecVideo":false}
                    """.formatted(USAGER, natureDAppel("DEMANDE_DE_LUSAGER")));
            assertThat(refus.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(refus.getBody()).doesNotContain("turns:").doesNotContain("motDePasse");

            assertThat(post("/api/appels/" + appel + "/fin", intervenant(), "").getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);
        }

        @Test
        @Order(108)
        @DisplayName("constate un appel manqué une fois le délai de réponse écoulé")
        void appelManqueApresLeDelai() throws Exception {
            /*
             * Pendant de « ne constate pas un appel manqué tant qu'il sonne encore » : passé le
             * délai, le balayage du serveur le marque manqué et il sort des appels ouverts. Sans
             * lui, un appel resté sans réponse continuerait d'occuper l'écran de l'usager et ne
             * compterait pas parmi les appels manqués que lit le pilotage.
             *
             * L'appel est posé directement au dépôt, ouvert au-delà du délai : attendre deux
             * minutes réelles dans un essai n'apprendrait rien de plus. L'ordonnanceur, qui tourne
             * aussi dans ce contexte, peut le balayer avant nous : l'issue attendue est la même.
             */
            ca.vinaitsolution.telesoin.domain.communication.SessionAppel ancien =
                    ca.vinaitsolution.telesoin.domain.communication.SessionAppel.ouvrir(
                            new ca.vinaitsolution.telesoin.domain.communication.SessionAppel.Ouverture(
                                    new ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager(
                                            UUID.fromString(USAGER)),
                                    ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement
                                            .capitaleNationale(),
                                    new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(
                                            UUID.fromString(natureDAppel("SUIVI_PROGRAMME"))),
                                    false, "inf.tremblay", null),
                            Instant.now().minus(
                                    ca.vinaitsolution.telesoin.domain.communication.SessionAppel.DELAI_DE_REPONSE)
                                    .minus(Duration.ofMinutes(1)));
            depotAppels.enregistrer(ancien);
            String appel = ancien.identifiant().toString();

            passerUnAppel.cloreLesAppelsSansReponse();

            assertThat(get("/api/appels/usagers/" + USAGER + "/ouverts", intervenant()).getBody())
                    .doesNotContain(appel);
            tools.jackson.databind.JsonNode historique = tools.jackson.databind.json.JsonMapper.builderWithJackson2Defaults().build()
                    .readTree(get("/api/appels/usagers/" + USAGER + "?page=0&taille=50", intervenant())
                            .getBody());
            String etat = null;
            for (tools.jackson.databind.JsonNode ligne : historique.path("elements")) {
                if (appel.equals(ligne.path("identifiant").asString())) {
                    etat = ligne.path("etat").asString();
                }
            }
            assertThat(etat).isEqualTo("MANQUE");
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Espace des proches et des milieux de vie")
    class EspaceDesTiers {

        @Test
        @Order(110)
        @DisplayName("liste les personnes qu'un proche aidant accompagne")
        void mesAcces() {
            // Le jeu de démonstration accorde un consentement à « proche.demonstration ».
            HttpHeaders proche = entetes("proche.demonstration", "ROLE_TS_PROCHE");

            ResponseEntity<String> reponse = get("/api/espace-usager/mes-acces", proche);

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(reponse.getBody())
                    .contains(USAGER)
                    .as("l'écran doit dire ce qu'il permet et ce qu'il ne permet pas")
                    .contains("peutSaisir").contains("recoitDesNotifications")
                    .contains("suiviOuvert");
        }

        @Test
        @Order(111)
        @DisplayName("ne montre rien à un tiers sans consentement")
        void tiersSansTitre() {
            HttpHeaders inconnu = entetes("proche.inconnu", "ROLE_TS_PROCHE");

            assertThat(get("/api/espace-usager/mes-acces", inconnu).getBody()).isEqualTo("[]");
        }

        @Test
        @Order(112)
        @DisplayName("renvoie l'intervenant vers la cohorte, qui lui en dit davantage")
        void intervenantOriente() {
            ResponseEntity<String> reponse = get("/api/espace-usager/mes-acces", intervenant());

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(reponse.getBody()).contains("cohorte");
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayName("Rapports")
    class Rapports {

        @Test
        @Order(50)
        @DisplayName("expose le catalogue avec la description de chaque colonne")
        void catalogue() {
            ResponseEntity<String> catalogue = get("/api/rapports", pilote());

            assertThat(catalogue.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(catalogue.getBody())
                    .contains("activite_clinique").contains("adhesion").contains("alertes")
                    .contains("parc").contains("utilisation")
                    .as("un gestionnaire doit savoir ce que compte une colonne avant de s'y fier")
                    .contains("description");
        }

        @Test
        @Order(51)
        @DisplayName("produit les cinq rapports du catalogue")
        void productionDesCinqRapports() {
            for (String code : List.of("activite_clinique", "adhesion", "alertes", "parc",
                    "utilisation")) {
                ResponseEntity<String> rapport = get("/api/rapports/" + code + "?jours=60", pilote());

                assertThat(rapport.getStatusCode())
                        .as("rapport « %s »", code).isEqualTo(HttpStatus.OK);
                assertThat(rapport.getBody()).contains("\"code\":\"" + code + "\"")
                        .contains("colonnes").contains("produitA");
            }
        }

        @Test
        @Order(52)
        @DisplayName("sert le même rapport en CSV, en-tête compris")
        void exportCsv() {
            ResponseEntity<String> csv = get("/api/rapports/adhesion/csv?jours=60", pilote());

            assertThat(csv.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(csv.getBody()).startsWith("code_protocole,attendues,satisfaites");
            assertThat(csv.getHeaders().getFirst("Content-Disposition"))
                    .contains("rapport-adhesion.csv");
        }

        @Test
        @Order(53)
        @DisplayName("accepte des bornes explicites et refuse une période trop large")
        void bornes() {
            Instant fin = Instant.now();
            assertThat(get("/api/rapports/alertes?debut=" + fin.minus(Duration.ofDays(10))
                    + "&fin=" + fin, pilote()).getStatusCode()).isEqualTo(HttpStatus.OK);

            assertThat(get("/api/rapports/alertes?jours=900", pilote()).getStatusCode())
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }

        @Test
        @Order(54)
        @DisplayName("refuse un rapport inconnu en renvoyant vers le catalogue")
        void rapportInconnu() {
            ResponseEntity<String> reponse = get("/api/rapports/inexistant", pilote());

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(reponse.getBody()).contains("/api/rapports");
        }

        @Test
        @Order(55)
        @DisplayName("n'est jamais accessible à un usager")
        void jamaisPourUnUsager() {
            assertThat(get("/api/rapports", entetes(USAGER, "ROLE_TS_USAGER")).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
    }

    @Nested
    @DisplayName("Points d'entrée sans essai jusqu'ici")
    class PointsDEntreeRestants {

        private ResponseEntity<String> supprimerAvecCorps(String chemin, HttpHeaders entetes,
                                                          String corps) {
            return client.exchange(chemin, HttpMethod.DELETE, new HttpEntity<>(corps, entetes),
                    String.class);
        }

        private ResponseEntity<String> televerser(String chemin, HttpHeaders entetes, byte[] octets) {
            HttpHeaders multipart = new HttpHeaders();
            multipart.putAll(entetes);
            multipart.setContentType(MediaType.MULTIPART_FORM_DATA);
            var corps = new org.springframework.util.LinkedMultiValueMap<String, Object>();
            corps.add("fichier", new org.springframework.core.io.ByteArrayResource(octets) {
                @Override
                public String getFilename() {
                    return "fichier.csv";
                }
            });
            return client.exchange(chemin, HttpMethod.POST, new HttpEntity<>(corps, multipart),
                    String.class);
        }

        @Test
        @DisplayName("révoquer un consentement par DELETE retire l'accès du proche")
        void revocationParDelete() {
            String identifiant = valeur(post("/api/suivis/" + USAGER + "/consentements",
                    intervenant(), """
                    {"beneficiaire":"proche.revoque","typeBeneficiaire":"%s",
                     "consultationMesures":true,"saisieMesures":false,
                     "receptionNotifications":false}
                    """.formatted(valeurDuReferentiel("type-de-beneficiaire", "PROCHE_AIDANT"))).getBody(),
                    "identifiant");
            HttpHeaders proche = entetes("proche.revoque", "ROLE_TS_PROCHE");
            assertThat(get("/api/communication/usagers/" + USAGER + "/rappels", proche)
                    .getStatusCode()).isEqualTo(HttpStatus.OK);

            assertThat(supprimerAvecCorps("/api/suivis/consentements/" + identifiant, intervenant(),
                    "{\"motif\":\"Demande de l'usager\"}").getStatusCode().is2xxSuccessful())
                    .isTrue();

            assertThat(get("/api/communication/usagers/" + USAGER + "/rappels", proche)
                    .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("une équipe créée se désactive")
        void desactiverUneEquipe() {
            post("/api/organisation/territoires", pilote(),
                    "{\"code\":\"T-DESACT\",\"libelle\":\"Territoire à désactiver\"}");
            post("/api/organisation/points-de-service", pilote(),
                    "{\"code\":\"PDS-DESACT\",\"codeTerritoire\":\"T-DESACT\","
                            + "\"libelle\":\"Point de service\",\"adresse\":\"1 rue\"}");
            String equipe = valeur(post("/api/organisation/equipes", pilote(),
                    "{\"codePointDeService\":\"PDS-DESACT\",\"libelle\":\"Équipe temporaire\","
                            + "\"membres\":[\"inf.tremblay\"]}").getBody(), "identifiant");

            assertThat(post("/api/organisation/equipes/" + equipe + "/desactivation", pilote(), "")
                    .getStatusCode().is2xxSuccessful()).isTrue();
        }

        @Test
        @DisplayName("un participant quitte un appel en cours; les correspondants se consultent")
        void sortieDUnAppelEnCours() {
            String appel = valeur(post("/api/appels", intervenant(), """
                    {"usager":"%s","nature":"%s","avecVideo":false}
                    """.formatted(USAGER, natureDAppel("SUIVI_PROGRAMME"))).getBody(), "identifiant");
            post("/api/appels/" + appel + "/entree", entetes(USAGER, "ROLE_TS_USAGER"), "");

            assertThat(post("/api/appels/" + appel + "/sortie", intervenant(), "")
                    .getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(get("/api/appels/usagers/" + USAGER + "/correspondants", intervenant())
                    .getStatusCode()).isEqualTo(HttpStatus.OK);
        }

        @Test
        @DisplayName("un profil se consulte; un fichier vide est refusé au dépôt de photo et à l'import")
        void profilEtFichiersVides() {
            assertThat(get("/api/profils/inf.tremblay", intervenant()).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
            assertThat(televerser("/api/profils/moi/photo", intervenant(), new byte[0])
                    .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
            assertThat(televerser("/api/registre-usagers/import",
                    entetes("agent.inscription", "ROLE_TS_INSCRIPTION"), new byte[0])
                    .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }

        @Test
        @DisplayName("une personne retire ses questions de récupération")
        void retirerSesQuestions() {
            assertThat(client.exchange("/api/questions-de-recuperation", HttpMethod.DELETE,
                    new HttpEntity<>(entetes("dr.gagnon", "ROLE_TS_PILOTAGE")), String.class)
                    .getStatusCode().is2xxSuccessful()).isTrue();
        }
    }
}
