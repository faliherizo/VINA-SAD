package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-642 (ADR-0244) — contrat joué sur chaque SGBD, par la voie HTTP : l'invitation au portail exige l'accord de
 * l'usager à la finalité « portail », ne rend son code qu'une fois, n'en garde rien de lisible, se révoque; un compte
 * de proche se lie et se délie; refus par défaut à l'usager, au proche, à l'administration et aux autres
 * établissements.
 *
 * <p>US-644 : la remise suit la règle des deux canaux, ne part qu'aux coordonnées de la fiche, se refuse quand le
 * canal n'a pas de fournisseur (ni relais ni texto dans cet environnement d'essai), et le journal n'en garde que les
 * canaux.
 */
public interface ContratDuPortailDeLUsager {

    ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    MockMvc mvc();

    /** Un établissement de la base essayée, où l'essai inscrit sa fiche. */
    String etablissement();

    /** Un autre établissement de la même base. */
    String autreEtablissement();

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String etablissement,
                                                String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai.642." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", etablissement).header("X-Telesoin-Roles", role)
                .header("Accept-Language", "fr-CA").contentType(MediaType.APPLICATION_JSON);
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

    private MockHttpServletRequestBuilder infirmiere(MockHttpServletRequestBuilder requete) {
        return comme(requete, etablissement(), "ROLE_TS_INTERVENANT");
    }

    private static String nam() {
        String debut = "PORT%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String inscrire() throws Exception {
        return inscrire(Map.of());
    }

    private String inscrire(Map<String, String> coordonnees) throws Exception {
        Map<String, String> fiche = new java.util.HashMap<>(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Rita",
                "dateDeNaissance", "1948-05-31"));
        fiche.putAll(coordonnees);
        return lire(comme(post("/api/registre-usagers"), etablissement(), "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(fiche)), 201).get("identifiant").asString();
    }

    private MockHttpServletRequestBuilder remettre(String usager, String auteur, String lien, String code)
            throws Exception {
        return post("/api/registre-usagers/" + usager + "/portail/invitations").header("X-Telesoin-Utilisateur", auteur)
                .header("X-Telesoin-Etablissement", etablissement()).header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT")
                .header("Accept-Language", "fr-CA").contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("nature", "USAGER", "canalDuLien", lien, "canalDuCode", code,
                        "langue", "en-CA")));
    }

    private String refus(MockHttpServletRequestBuilder requete) throws Exception {
        return lire(requete, 422).get("detail").asString();
    }

    private String valeur(String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), etablissement(), "ROLE_TS_PILOTAGE"),
                200)) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    private void accorderLePortail(String usager) throws Exception {
        lire(infirmiere(post("/api/registre-usagers/" + usager + "/consentements-par-finalite"))
                .content(JSON.writeValueAsString(Map.of("finalite", valeur("finalite-de-consentement", "PORTAIL"),
                        "nature", "ACCORD", "moyen", valeur("moyen-de-recueil-du-consentement", "VERBAL_EN_PERSONNE"),
                        "versionDuTexte", "PORTAIL v1"))), 201);
    }

    private MockHttpServletRequestBuilder inviterLUsager(String usager) throws Exception {
        return infirmiere(post("/api/registre-usagers/" + usager + "/portail/invitations"))
                .content(JSON.writeValueAsString(Map.of("nature", "USAGER")));
    }

    @Test
    @DisplayName("sans accord au portail, refus; avec, le code et le lien partent une fois, rien de lisible n'est gardé")
    default void invitationDeLUsager() throws Exception {
        String rita = inscrire();
        assertThat(lire(inviterLUsager(rita), 422).get("detail").asString()).contains("consignez son accord");
        accorderLePortail(rita);

        JsonNode remise = lire(inviterLUsager(rita), 201);
        String code = remise.get("codeDeRemise").asString();
        String jeton = remise.get("lienDActivation").asString().substring("/activation#jeton=".length());

        assertThat(code).matches("[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{8}");
        assertThat(remise.get("invitation").get("etat").asString()).isEqualTo("ACTIVE");
        assertThat(lire(inviterLUsager(rita), 422).get("detail").asString()).contains("révoquez-la");
        String portail = appeler(infirmiere(get("/api/registre-usagers/" + rita + "/portail")))
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(portail).contains("\"etat\":\"ACTIVE\"").doesNotContain(code, jeton, "empreinte");
    }

    @Test
    @DisplayName("révoquée, l'invitation se lit comme telle, ne se révoque pas deux fois, et une nouvelle peut partir")
    default void revocation() throws Exception {
        String rita = inscrire();
        accorderLePortail(rita);
        String invitation = lire(inviterLUsager(rita), 201).get("invitation").get("identifiant").asString();
        String revoquer = "/api/registre-usagers/" + rita + "/portail/invitations/" + invitation + "/revocation";

        lire(infirmiere(post(revoquer)), 204);

        assertThat(lire(infirmiere(get("/api/registre-usagers/" + rita + "/portail")), 200)
                .get("invitationDeLUsager").get("etat").asString()).isEqualTo("REVOQUEE");
        lire(infirmiere(post(revoquer)), 422);
        lire(infirmiere(post("/api/registre-usagers/" + rita + "/portail/invitations/" + UUID.randomUUID()
                + "/revocation")), 404);
        lire(inviterLUsager(rita), 201);
    }

    @Test
    @DisplayName("un compte de proche se lie par consentement, se délie, et un nouveau proche s'invite")
    default void proches() throws Exception {
        String rita = inscrire();
        String proche = "proche.642." + UUID.randomUUID().toString().substring(0, 8);
        lire(comme(post("/api/administration/comptes"), etablissement(), "ROLE_TS_ADMINISTRATION")
                .content(JSON.writeValueAsString(Map.of("identifiant", proche, "nomAffichage", "Marc Boucher",
                        "roles", List.of("ROLE_TS_PROCHE"), "motDePasseInitial", "MotDePasseAssezLong642!"))), 201);
        String base = "/api/registre-usagers/" + rita + "/portail";

        String consentement = lire(infirmiere(post(base + "/proches")).content(JSON.writeValueAsString(Map.of(
                "identifiant", proche, "consultation", true, "saisie", false, "notifications", true))), 201)
                .get("consentement").asString();
        JsonNode lie = lire(infirmiere(get(base)), 200).get("prochesLies");
        assertThat(lie).hasSize(1);
        assertThat(lie.get(0).get("nom").asString()).isEqualTo("Marc Boucher");
        lire(infirmiere(post(base + "/proches")).content(JSON.writeValueAsString(Map.of("identifiant", proche,
                "consultation", true))), 422);
        lire(infirmiere(post(base + "/proches")).content(JSON.writeValueAsString(Map.of("identifiant",
                "inconnu.642", "consultation", true))), 422);

        lire(infirmiere(delete(base + "/proches/" + consentement)), 204);
        assertThat(lire(infirmiere(get(base)), 200).get("prochesLies")).isEmpty();

        JsonNode invite = lire(infirmiere(post(base + "/invitations")).content(JSON.writeValueAsString(Map.of(
                "nature", "PROCHE", "nomDuProche", "Hélène Côté", "consultation", true))), 201);
        assertThat(invite.get("invitation").get("nature").asString()).isEqualTo("PROCHE");
        assertThat(lire(infirmiere(get(base)), 200).get("invitationsDeProches")).hasSize(1);
    }

    @Test
    @DisplayName("refus par défaut : usager, proche, administration et pilotage refusés; autre établissement : 404")
    default void refusParDefaut() throws Exception {
        String rita = inscrire();
        String base = "/api/registre-usagers/" + rita + "/portail";
        for (String role : List.of("ROLE_TS_USAGER", "ROLE_TS_PROCHE", "ROLE_TS_ADMINISTRATION", "ROLE_TS_PILOTAGE")) {
            assertThat(appeler(comme(get(base), etablissement(), role)).getStatus()).as(role).isEqualTo(403);
            assertThat(appeler(comme(post(base + "/invitations"), etablissement(), role)
                    .content("{\"nature\":\"USAGER\"}")).getStatus()).as(role).isEqualTo(403);
        }
        assertThat(appeler(comme(get(base), autreEtablissement(), "ROLE_TS_INTERVENANT")).getStatus())
                .isEqualTo(404);
        assertThat(appeler(comme(post(base + "/invitations"), autreEtablissement(), "ROLE_TS_INTERVENANT")
                .content("{\"nature\":\"USAGER\"}")).getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("US-644 : deux canaux, jamais le code par courriel, seulement les coordonnées de la fiche; le journal "
            + "garde les canaux, ni le jeton ni le code")
    default void canauxDeRemise() throws Exception {
        String rita = inscrire();
        accorderLePortail(rita);
        String auteur = "essai.644." + UUID.randomUUID().toString().substring(0, 8);

        assertThat(refus(remettre(rita, auteur, "TEXTO", "COURRIEL"))).contains("jamais par courriel");
        assertThat(refus(remettre(rita, auteur, "TEXTO", "TEXTO"))).contains("deux canaux différents");
        assertThat(refus(remettre(rita, auteur, "LETTRE", "EN_PERSONNE"))).contains("même remise");
        assertThat(refus(remettre(rita, auteur, "COURRIEL", "EN_PERSONNE"))).contains("aucun courriel");
        assertThat(refus(remettre(rita, auteur, "TEXTO", "LETTRE"))).contains("aucun téléphone");
        assertThat(refus(infirmiere(post("/api/registre-usagers/" + rita + "/portail/invitations"))
                .content(JSON.writeValueAsString(Map.of("nature", "PROCHE", "nomDuProche", "Hélène Côté",
                        "consultation", true, "canalDuLien", "COURRIEL", "canalDuCode", "LETTRE")))))
                .contains("en main propre");

        JsonNode lettre = lire(remettre(rita, auteur, "LETTRE", "LETTRE"), 201);

        assertThat(lettre.get("codeDeRemise").asString()).hasSize(8);
        assertThat(lettre.get("lienDActivation").asString()).startsWith("/activation#jeton=");
        assertThat(lettre.get("remise").get("lien").asString()).isEqualTo("LETTRE");
        JsonNode journal = lire(comme(get("/api/utilisation/journal?taille=100"), etablissement(),
                "ROLE_TS_PILOTAGE"), 200).get("elements");
        List<String> precisions = new java.util.ArrayList<>();
        journal.forEach(entree -> {
            if (auteur.equals(entree.get("auteur").asString()) && entree.get("reussi").asBoolean()) {
                precisions.add(entree.get("precision").asString());
            }
        });
        assertThat(precisions).containsExactly("remise : lien LETTRE, code LETTRE");
        assertThat(journal.toString()).doesNotContain(lettre.get("codeDeRemise").asString(),
                lettre.get("lienDActivation").asString().substring(18));
    }

    @Test
    @DisplayName("US-644 : la fiche porte courriel et téléphone, mais aucun fournisseur n'est configuré ici : le canal "
            + "se dit indisponible et aucune invitation n'est émise")
    default void canalIndisponible() throws Exception {
        String rita = inscrire(Map.of("telephone", "418 555-0142", "courriel", "rita.644@exemple.invalid"));
        accorderLePortail(rita);
        String auteur = "essai.644." + UUID.randomUUID().toString().substring(0, 8);

        assertThat(refus(remettre(rita, auteur, "COURRIEL", "EN_PERSONNE"))).contains("courriel n'est pas configuré");
        assertThat(refus(remettre(rita, auteur, "TEXTO", "LETTRE"))).contains("texto n'est pas configuré");

        JsonNode portail = lire(infirmiere(get("/api/registre-usagers/" + rita + "/portail")), 200);
        assertThat(portail.path("invitationDeLUsager").isMissingNode() || portail.get("invitationDeLUsager").isNull())
                .isTrue();
    }
}
