package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-650 (ADR-0244) — contrat joué sur chaque SGBD, par la voie HTTP : le formulaire public répond toujours le même
 * accusé — fiche concordante, aucune fiche, courriel différent, homonymes, établissement inconnu, défi faux, piège
 * rempli —; l'examen hors requête accepte la seule concordance unique et envoie le lien sans code au courriel de la
 * fiche, qui s'active par la date de naissance avec le second facteur imposé; le frein compte les envois par adresse;
 * la file du personnel se lit, s'accepte et se rejette sous sa permission, dans son seul établissement; l'échue
 * s'épure.
 */
public interface ContratDesDemandesDAcces {

    ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    String NAISSANCE = "1948-05-31";
    String MOT_DE_PASSE = "Un mot de passe assez long 650";
    Pattern LIEN = Pattern.compile("/activation#jeton=([A-Za-z0-9_-]+)&demande=1");

    MockMvc mvc();

    /** Un établissement en service de la base essayée. */
    String etablissement();

    /** Un autre établissement de la même base. */
    String autreEtablissement();

    /** Les courriels que l'application a remis au relais. */
    BoiteDesCourrielsDEssai.Boite boite();

    /** Un passage de l'ordonnanceur sur l'établissement essayé : épurer, puis examiner. */
    void traiter();

    /** Fait échoir cette demande, comme si son délai était passé. */
    void faireEchoir(String demande);

    /** Vrai si cette demande est encore en base, quel que soit son état. */
    boolean enBase(String demande);

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String etablissement,
                                                String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai.650." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", etablissement).header("X-Telesoin-Roles", role)
                .header("Accept-Language", "fr-CA").contentType(MediaType.APPLICATION_JSON);
    }

    private MockHttpServletRequestBuilder intervenante(MockHttpServletRequestBuilder requete) {
        return comme(requete, etablissement(), "ROLE_TS_INTERVENANT");
    }

    private MockHttpServletResponse appeler(MockHttpServletRequestBuilder requete) throws Exception {
        return mvc().perform(requete).andReturn().getResponse();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete, int attendu) throws Exception {
        MockHttpServletResponse reponse = appeler(requete);
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isEqualTo(attendu);
        return corps.isEmpty() ? JSON.nullNode() : JSON.readTree(corps);
    }

    /** Une adresse d'essai par envoi : le frein par adresse ne mêle pas les essais entre eux. */
    private static String adresse() {
        ThreadLocalRandom alea = ThreadLocalRandom.current();
        return "10.%d.%d.%d".formatted(alea.nextInt(256), alea.nextInt(256), alea.nextInt(1, 255));
    }

    private static String nam(String nom) {
        String debut = (nom.toUpperCase().replaceAll("[^A-Z]", "") + "XXX").substring(0, 3) + "M"
                + "%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    /** Un nom propre à l'essai : la file d'un établissement partagé entre essais ne les mêle pas. */
    private static String nomUnique(String nom) {
        return nom + " " + ThreadLocalRandom.current().ints(6, 'a', 'z' + 1)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append);
    }

    private String inscrire(String prenom, String nom, String courriel) throws Exception {
        Map<String, Object> fiche = new HashMap<>(Map.of("nam", nam(nom), "nom", nom, "prenom", prenom,
                "dateDeNaissance", NAISSANCE));
        if (courriel != null) {
            fiche.put("courriel", courriel);
        }
        return lire(comme(post("/api/registre-usagers"), etablissement(), "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(fiche)), 201).get("identifiant").asString();
    }

    /** Le défi servi au formulaire, et la preuve de travail que le navigateur aurait trouvée. */
    private Map<String, String> defiResolu() throws Exception {
        JsonNode defi = lire(get("/api/demandes-d-acces/defi"), 200);
        String corps = defi.get("defi").asString();
        int difficulte = defi.get("difficulte").asInt();
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        for (long preuve = 0; ; preuve++) {
            byte[] empreinte = sha.digest((corps + ":" + preuve).getBytes(StandardCharsets.UTF_8));
            if (bitsNulsEnTete(empreinte) >= difficulte) {
                return Map.of("defi", corps, "preuve", Long.toString(preuve));
            }
        }
    }

    private static int bitsNulsEnTete(byte[] octets) {
        int bits = 0;
        for (byte octet : octets) {
            if (octet != 0) {
                return bits + Integer.numberOfLeadingZeros(octet & 0xFF) - 24;
            }
            bits += 8;
        }
        return bits;
    }

    private static Map<String, Object> demande(String etablissement, String prenom, String nom, String courriel) {
        Map<String, Object> demande = new HashMap<>(Map.of("etablissement", etablissement, "prenom", prenom,
                "nom", nom, "dateDeNaissance", NAISSANCE, "courriel", courriel, "accord", true, "langue", "fr-CA"));
        demande.put("defi", "0.inconnu.signature");
        demande.put("preuve", "0");
        return demande;
    }

    private MockHttpServletResponse deposer(Map<String, Object> demande, String adresse) throws Exception {
        return appeler(post("/api/demandes-d-acces").contentType(MediaType.APPLICATION_JSON)
                .header("Accept-Language", "fr-CA").content(JSON.writeValueAsString(demande))
                .with(requete -> {
                    requete.setRemoteAddr(adresse);
                    return requete;
                }));
    }

    /** Le dépôt tel que l'envoie le formulaire, défi résolu, depuis une adresse neuve. */
    private MockHttpServletResponse deposerResolu(Map<String, Object> demande) throws Exception {
        Map<String, Object> resolue = new HashMap<>(demande);
        resolue.putAll(defiResolu());
        return deposer(resolue, adresse());
    }

    private List<JsonNode> file(String etablissement) throws Exception {
        JsonNode page = lire(comme(get("/api/demandes-d-acces/file").param("taille", "200"), etablissement,
                "ROLE_TS_INTERVENANT"), 200);
        return StreamSupport.stream(page.get("elements").spliterator(), false).toList();
    }

    private List<String> nomsEnFile(String etablissement) throws Exception {
        return file(etablissement).stream().map(vue -> vue.get("nom").asString()).toList();
    }

    private String identifiantEnFile(String nom) throws Exception {
        return file(etablissement()).stream().filter(vue -> vue.get("nom").asString().equals(nom)).findFirst()
                .orElseThrow(() -> new AssertionError("absente de la file : " + nom)).get("identifiant").asString();
    }

    private String etatDuPortail(String usager) throws Exception {
        JsonNode invitation = lire(intervenante(get("/api/registre-usagers/" + usager + "/portail")), 200)
                .get("invitationDeLUsager");
        return invitation == null || invitation.isNull() ? "AUCUNE" : invitation.get("etat").asString();
    }

    private String jetonRecu(String courriel) {
        List<BoiteDesCourrielsDEssai.Recu> recus = boite().pour(courriel);
        assertThat(recus).as("courriels reçus par " + courriel).hasSize(1);
        Matcher lien = LIEN.matcher(recus.get(0).texte());
        assertThat(lien.find()).as(recus.get(0).texte()).isTrue();
        return lien.group(1);
    }

    @Test
    @DisplayName("le même accusé pour toute demande; seule la concordance unique, courriel compris, est acceptée et "
            + "reçoit le lien sans code au courriel de sa fiche; les autres attendent en file; rien n'entre sans défi")
    default void accusesIdentiquesEtConcordance() throws Exception {
        String rita = nomUnique("Tremblay");
        String courrielDeRita = "rita." + UUID.randomUUID() + "@exemple.invalid";
        String usagere = inscrire("Rita", rita, courrielDeRita);
        String homonymes = nomUnique("Gagnon");
        inscrire("Paul", homonymes, "paul.1@exemple.invalid");
        inscrire("Paul", homonymes, "paul.2@exemple.invalid");
        String inconnu = nomUnique("Inconnu");
        String sansDefi = nomUnique("Robot");
        String piege = nomUnique("Piege");
        List<MockHttpServletResponse> reponses = new ArrayList<>();

        reponses.add(deposerResolu(demande(etablissement(), "RITA", rita.toLowerCase(), courrielDeRita.toUpperCase())));
        reponses.add(deposerResolu(demande(etablissement(), "Rita", rita, "autre@exemple.invalid")));
        reponses.add(deposerResolu(demande(etablissement(), "Paul", homonymes, "paul.1@exemple.invalid")));
        reponses.add(deposerResolu(demande(etablissement(), "Ana", inconnu, "ana@exemple.invalid")));
        reponses.add(deposerResolu(demande("INCONNU-650", "Rita", rita, courrielDeRita)));
        reponses.add(deposer(demande(etablissement(), "Rita", sansDefi, courrielDeRita), adresse()));
        Map<String, Object> avecPiege = new HashMap<>(demande(etablissement(), "Rita", piege, courrielDeRita));
        avecPiege.put("siteWeb", "https://robot.invalid");
        reponses.add(deposerResolu(avecPiege));

        for (MockHttpServletResponse reponse : reponses) {
            assertThat(reponse.getStatus()).isEqualTo(202);
            assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo("{\"statut\":\"RECUE\"}");
        }
        assertThat(boite().pour(courrielDeRita)).isEmpty();
        traiter();

        assertThat(etatDuPortail(usagere)).isEqualTo("ACTIVE");
        assertThat(jetonRecu(courrielDeRita)).isNotBlank();
        assertThat(boite().pour("autre@exemple.invalid")).isEmpty();
        assertThat(boite().pour("paul.1@exemple.invalid")).isEmpty();
        List<String> enFile = nomsEnFile(etablissement());
        assertThat(enFile).contains(homonymes, inconnu).doesNotContain(sansDefi, piege);
        assertThat(enFile.stream().filter(rita::equals)).hasSize(1);
        assertThat(nomsEnFile(autreEtablissement())).doesNotContain(rita, homonymes, inconnu);
    }

    @Test
    @DisplayName("le lien de la demande s'active sans code de remise, par la date de naissance, et impose le second "
            + "facteur; une date fausse est refusée")
    default void activationSansCode() throws Exception {
        String nom = nomUnique("Lavoie");
        String courriel = "lavoie." + UUID.randomUUID() + "@exemple.invalid";
        inscrire("Jeanne", nom, courriel);
        assertThat(deposerResolu(demande(etablissement(), "Jeanne", nom, courriel)).getStatus()).isEqualTo(202);
        traiter();
        String jeton = jetonRecu(courriel);

        lire(activation(jeton, "1948-05-30"), 403);
        JsonNode active = lire(activation(jeton, NAISSANCE), 200);

        assertThat(active.get("nature").asString()).isEqualTo("USAGER");
        assertThat(active.get("secondFacteur").asString()).isEqualTo("IMPOSE");
    }

    private MockHttpServletRequestBuilder activation(String jeton, String naissance) throws Exception {
        return post("/api/activation").contentType(MediaType.APPLICATION_JSON).header("Accept-Language", "fr-CA")
                .content(JSON.writeValueAsString(Map.of("jeton", jeton, "dateDeNaissance", naissance,
                        "motDePasse", MOT_DE_PASSE)))
                .with(requete -> {
                    requete.setRemoteAddr(adresse());
                    return requete;
                });
    }

    @Test
    @DisplayName("le frein compte les envois d'une adresse, défi faux compris : le sixième de l'heure reçoit 429")
    default void frein() throws Exception {
        String adresse = adresse();
        Map<String, Object> demande = demande(etablissement(), "Rita", nomUnique("Frein"), "frein@exemple.invalid");
        for (int envoi = 0; envoi < 5; envoi++) {
            assertThat(deposer(demande, adresse).getStatus()).isEqualTo(202);
        }

        assertThat(deposer(demande, adresse).getStatus()).isEqualTo(429);
        assertThat(deposer(demande, adresse()).getStatus()).isEqualTo(202);
    }

    @Test
    @DisplayName("la file se lit, s'accepte et se rejette sous la permission d'inviter, dans son seul établissement; "
            + "une demande traitée ne l'est pas deux fois")
    default void fileDuPersonnel() throws Exception {
        String nom = nomUnique("Roy");
        String courriel = "roy." + UUID.randomUUID() + "@exemple.invalid";
        String fiche = inscrire("Lise", nom, courriel);
        String rejete = nomUnique("Rejet");
        deposerResolu(demande(etablissement(), "Lise", nom, "ancienne@exemple.invalid"));
        deposerResolu(demande(etablissement(), "Marc", rejete, "marc@exemple.invalid"));
        String aAccepter = identifiantEnFile(nom);
        String aRejeter = identifiantEnFile(rejete);
        String rapprochement = JSON.writeValueAsString(Map.of("usager", fiche));
        String motif = JSON.writeValueAsString(Map.of("motif", "Aucun dossier ouvert à ce nom."));

        assertThat(appeler(get("/api/demandes-d-acces/file")).getStatus()).isEqualTo(401);
        assertThat(appeler(comme(get("/api/demandes-d-acces/file"), etablissement(), "ROLE_TS_PILOTAGE"))
                .getStatus()).isEqualTo(403);
        assertThat(appeler(comme(post("/api/demandes-d-acces/" + aAccepter + "/acceptation"), etablissement(),
                "ROLE_TS_PILOTAGE").content(rapprochement)).getStatus()).isEqualTo(403);
        assertThat(appeler(comme(post("/api/demandes-d-acces/" + aAccepter + "/acceptation"), autreEtablissement(),
                "ROLE_TS_INTERVENANT").content(rapprochement)).getStatus()).isEqualTo(404);
        assertThat(appeler(comme(post("/api/demandes-d-acces/" + aRejeter + "/rejet"), autreEtablissement(),
                "ROLE_TS_INTERVENANT").content(motif)).getStatus()).isEqualTo(404);

        lire(intervenante(post("/api/demandes-d-acces/" + aAccepter + "/acceptation")).content(rapprochement), 204);
        lire(intervenante(post("/api/demandes-d-acces/" + aRejeter + "/rejet")).content(motif), 204);

        assertThat(etatDuPortail(fiche)).isEqualTo("ACTIVE");
        assertThat(jetonRecu(courriel)).isNotBlank();
        assertThat(boite().pour("ancienne@exemple.invalid")).isEmpty();
        assertThat(nomsEnFile(etablissement())).doesNotContain(nom, rejete);
        assertThat(appeler(intervenante(post("/api/demandes-d-acces/" + aRejeter + "/rejet")).content(motif))
                .getStatus()).isEqualTo(422);
    }

    @Test
    @DisplayName("une demande échue s'épure au passage suivant, même jamais examinée")
    default void epuration() throws Exception {
        String nom = nomUnique("Echue");
        deposerResolu(demande(etablissement(), "Anne", nom, "anne@exemple.invalid"));
        String echue = identifiantEnFile(nom);
        faireEchoir(echue);
        assertThat(nomsEnFile(etablissement())).doesNotContain(nom);
        assertThat(enBase(echue)).isTrue();

        traiter();

        assertThat(enBase(echue)).isFalse();
    }
}
