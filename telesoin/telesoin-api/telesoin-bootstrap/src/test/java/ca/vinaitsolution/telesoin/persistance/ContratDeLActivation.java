package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-643 (ADR-0244) — contrat joué sur chaque SGBD, par la voie HTTP publique : l'invitation s'active par le lien, le
 * code de remise et la date de naissance, sans session ni en-tête d'identité; le compte ouvert l'est dans
 * l'établissement de l'invitation seul, sous un identifiant attribué, et se connecte; tout refus est identique en statut
 * et en corps; cinq essais faux révoquent; l'échue, la révoquée et la consommée sont refusées; le second facteur
 * s'enrôle sous le compte de connexion; huit activations simultanées d'un même lien n'ouvrent qu'un compte, et des
 * essais faux simultanés sont tous comptés. Le frein, levé par le profil d'essai, s'éprouve dans
 * {@code ReglesDAuthentificationSurPostgresTest}.
 */
public interface ContratDeLActivation {

    ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    String NAISSANCE = "1948-05-31";
    String MOT_DE_PASSE = "Un mot de passe assez long 643";

    MockMvc mvc();

    /** Un établissement de la base essayée, où l'essai inscrit sa fiche. */
    String etablissement();

    /** Un autre établissement de la même base. */
    String autreEtablissement();

    /** Le calcul des codes temporels de l'application démarrée. */
    CalculTotp calculTotp();

    /** Fait échoir cette invitation, comme si son échéance était passée. */
    void faireEchoir(String invitation);

    /** Le lien et le code de remise d'une invitation, comme l'usager les reçoit, et l'invitation elle-même. */
    record Recue(String jeton, String code, String invitation) {
    }

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String etablissement,
                                                String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai.643." + role.toLowerCase())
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

    /** Une adresse d'essai par appel de contrat : le frein par adresse ne mêle pas les essais entre eux. */
    private static String adresse() {
        ThreadLocalRandom alea = ThreadLocalRandom.current();
        return "10.%d.%d.%d".formatted(alea.nextInt(256), alea.nextInt(256), alea.nextInt(1, 255));
    }

    /** L'activation telle que l'envoie la page publique : sans en-tête d'identité. */
    private static MockHttpServletRequestBuilder activation(Recue recue, String code, String naissance,
                                                            String adresse) throws Exception {
        return post("/api/activation").contentType(MediaType.APPLICATION_JSON).header("Accept-Language", "fr-CA")
                .content(JSON.writeValueAsString(Map.of("jeton", recue.jeton(), "code", code,
                        "dateDeNaissance", naissance, "motDePasse", MOT_DE_PASSE)))
                .with(demande -> {
                    demande.setRemoteAddr(adresse);
                    return demande;
                });
    }

    private static String nam() {
        String debut = "ACTI%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String inscrire() throws Exception {
        return lire(comme(post("/api/registre-usagers"), etablissement(), "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Rita",
                        "dateDeNaissance", NAISSANCE))), 201).get("identifiant").asString();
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

    private Recue inviter(String usager, Map<String, Object> demande) throws Exception {
        JsonNode remise = lire(infirmiere(post("/api/registre-usagers/" + usager + "/portail/invitations"))
                .content(JSON.writeValueAsString(demande)), 201);
        return new Recue(remise.get("lienDActivation").asString().substring("/activation#jeton=".length()),
                remise.get("codeDeRemise").asString(), remise.get("invitation").get("identifiant").asString());
    }

    private Recue inviterLUsager(String usager) throws Exception {
        lire(infirmiere(post("/api/registre-usagers/" + usager + "/consentements-par-finalite"))
                .content(JSON.writeValueAsString(Map.of("finalite", valeur("finalite-de-consentement", "PORTAIL"),
                        "nature", "ACCORD", "moyen", valeur("moyen-de-recueil-du-consentement", "VERBAL_EN_PERSONNE"),
                        "versionDuTexte", "PORTAIL v1"))), 201);
        return inviter(usager, Map.of("nature", "USAGER"));
    }

    private String etatDeLInvitationDeLUsager(String usager) throws Exception {
        return lire(infirmiere(get("/api/registre-usagers/" + usager + "/portail")), 200)
                .get("invitationDeLUsager").get("etat").asString();
    }

    private List<String> comptesDe(String etablissement) throws Exception {
        List<String> identifiants = new ArrayList<>();
        lire(comme(get("/api/administration/comptes"), etablissement, "ROLE_TS_ADMINISTRATION"), 200)
                .forEach(compte -> identifiants.add(compte.get("identifiant").asString()));
        return identifiants;
    }

    /**
     * Ces appels lancés ensemble, derrière une barrière de départ : chacun sur son fil, comme autant de navigateurs.
     * Le pool de connexions d'essai est plus petit que le nombre de fils; seule la tenante du verrou en a besoin.
     */
    private List<MockHttpServletResponse> simultanement(int fois, Callable<MockHttpServletRequestBuilder> requete)
            throws Exception {
        ExecutorService fils = Executors.newFixedThreadPool(fois);
        try {
            CountDownLatch depart = new CountDownLatch(1);
            List<Future<MockHttpServletResponse>> envois = new ArrayList<>();
            for (int fil = 0; fil < fois; fil++) {
                MockHttpServletRequestBuilder prete = requete.call();
                envois.add(fils.submit(() -> {
                    depart.await();
                    return appeler(prete);
                }));
            }
            depart.countDown();
            List<MockHttpServletResponse> reponses = new ArrayList<>();
            for (Future<MockHttpServletResponse> envoi : envois) {
                reponses.add(envoi.get(2, TimeUnit.MINUTES));
            }
            return reponses;
        } finally {
            fils.shutdownNow();
        }
    }

    private MockHttpServletRequestBuilder connexion(String identifiant) throws Exception {
        return post("/api/session").contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("identifiant", identifiant, "motDePasse", MOT_DE_PASSE)))
                .with(demande -> {
                    demande.setRemoteAddr(adresse());
                    return demande;
                });
    }

    @Test
    @DisplayName("réussie : identifiant attribué, compte de l'usager dans son seul établissement, invitation consommée, "
            + "connexion sous l'UUID de sa fiche")
    default void activationDeLUsager() throws Exception {
        String rita = inscrire();
        Recue recue = inviterLUsager(rita);

        JsonNode active = lire(activation(recue, recue.code().toLowerCase(), NAISSANCE, adresse()), 200);

        String identifiant = active.get("identifiant").asString();
        assertThat(identifiant).matches("[a-z2-9]{4}-[a-z2-9]{4}-[a-z2-9]{2}");
        assertThat(active.get("nature").asString()).isEqualTo("USAGER");
        assertThat(active.get("secondFacteur").asString()).isEqualTo("PROPOSE");
        assertThat(etatDeLInvitationDeLUsager(rita)).isEqualTo("CONSOMMEE");
        assertThat(comptesDe(etablissement())).contains(identifiant);
        assertThat(comptesDe(autreEtablissement())).doesNotContain(identifiant);
        JsonNode session = lire(connexion(identifiant), 200);
        assertThat(session.get("identifiant").asString()).isEqualTo(rita);
        assertThat(session.get("roles").toString()).contains("ROLE_TS_USAGER");
        assertThat(appeler(comme(get("/api/registre-usagers/" + rita + "/portail"), autreEtablissement(),
                "ROLE_TS_INTERVENANT")).getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("tout refus est identique en statut et en corps : jeton inconnu, code faux, date fausse, échue, "
            + "révoquée, consommée")
    default void refusIndifferencies() throws Exception {
        String rita = inscrire();
        Recue recue = inviterLUsager(rita);
        List<MockHttpServletResponse> refus = new ArrayList<>();
        refus.add(appeler(activation(new Recue("inconnu", recue.code(), null), recue.code(), NAISSANCE, adresse())));
        refus.add(appeler(activation(recue, "AAAAAAAA", NAISSANCE, adresse())));
        refus.add(appeler(activation(recue, recue.code(), "1948-05-30", adresse())));

        faireEchoir(recue.invitation());
        refus.add(appeler(activation(recue, recue.code(), NAISSANCE, adresse())));

        Recue revoquee = inviter(rita, Map.of("nature", "PROCHE", "nomDuProche", "Hélène Côté", "consultation", true));
        lire(infirmiere(post("/api/registre-usagers/" + rita + "/portail/invitations/" + revoquee.invitation()
                + "/revocation")), 204);
        refus.add(appeler(activation(revoquee, revoquee.code(), NAISSANCE, adresse())));

        Recue consommee = inviter(rita, Map.of("nature", "PROCHE", "nomDuProche", "Marc Boucher", "consultation", true));
        lire(activation(consommee, consommee.code(), NAISSANCE, adresse()), 200);
        refus.add(appeler(activation(consommee, consommee.code(), NAISSANCE, adresse())));

        MockHttpServletResponse premier = refus.get(0);
        assertThat(premier.getStatus()).isEqualTo(403);
        assertThat(premier.getContentAsString(StandardCharsets.UTF_8)).contains("date de naissance");
        for (MockHttpServletResponse autre : refus) {
            assertThat(autre.getStatus()).isEqualTo(premier.getStatus());
            assertThat(autre.getContentAsString(StandardCharsets.UTF_8))
                    .isEqualTo(premier.getContentAsString(StandardCharsets.UTF_8));
        }
    }

    @Test
    @DisplayName("cinq essais faux révoquent l'invitation : le bon code ne l'ouvre plus, l'équipe la voit révoquée")
    default void cinqEssaisFaux() throws Exception {
        String rita = inscrire();
        Recue recue = inviterLUsager(rita);
        for (int essai = 0; essai < 5; essai++) {
            lire(activation(recue, "AAAAAAAA", NAISSANCE, adresse()), 403);
        }

        lire(activation(recue, recue.code(), NAISSANCE, adresse()), 403);
        assertThat(etatDeLInvitationDeLUsager(rita)).isEqualTo("REVOQUEE");
    }

    @Test
    @DisplayName("le proche : son compte, nommé par l'invitation, lié au dossier par le consentement de l'usager")
    default void activationDuProche() throws Exception {
        String rita = inscrire();
        Recue recue = inviter(rita, Map.of("nature", "PROCHE", "nomDuProche", "Hélène Côté", "consultation", true,
                "notifications", true));

        JsonNode active = lire(activation(recue, recue.code(), NAISSANCE, adresse()), 200);

        assertThat(active.get("nature").asString()).isEqualTo("PROCHE");
        JsonNode lies = lire(infirmiere(get("/api/registre-usagers/" + rita + "/portail")), 200).get("prochesLies");
        assertThat(lies).hasSize(1);
        assertThat(lies.get(0).get("nom").asString()).isEqualTo("Hélène Côté");
    }

    @Test
    @DisplayName("le second facteur s'enrôle sous le compte de connexion : la connexion suivante l'exige")
    default void enrolementDuSecondFacteur() throws Exception {
        String rita = inscrire();
        Recue recue = inviterLUsager(rita);
        lire(post("/api/activation/second-facteur"), 403);

        MvcResult resultat = mvc().perform(activation(recue, recue.code(), NAISSANCE, adresse())).andReturn();
        String identifiant = JSON.readTree(resultat.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("identifiant").asString();
        MockHttpSession session = (MockHttpSession) resultat.getRequest().getSession(false);
        String secret = lire(post("/api/activation/second-facteur").session(session), 200).get("secret").asString();
        String code = calculTotp().codePour(secret, Instant.now().getEpochSecond() / CalculTotp.SECONDES_PAR_PAS);
        JsonNode secours = lire(post("/api/activation/second-facteur/confirmation").session(session)
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("code", code))), 200);

        assertThat(secours).isNotEmpty();
        lire(post("/api/activation/second-facteur").session(session), 403);
        assertThat(lire(connexion(identifiant), 200).get("secondFacteurExige").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("huit activations simultanées du même lien, toutes valides : une seule réussit, un seul compte "
            + "s'ouvre, les sept autres reçoivent le refus indifférencié")
    default void activationsSimultanees() throws Exception {
        String rita = inscrire();
        Recue recue = inviterLUsager(rita);
        List<String> avant = comptesDe(etablissement());
        MockHttpServletResponse refusDeReference = appeler(activation(recue, "AAAAAAAA", "1948-05-30", adresse()));

        List<MockHttpServletResponse> reponses = simultanement(8,
                () -> activation(recue, recue.code(), NAISSANCE, adresse()));

        List<MockHttpServletResponse> reussies = reponses.stream().filter(reponse -> reponse.getStatus() == 200)
                .toList();
        assertThat(reussies).hasSize(1);
        String identifiant = JSON.readTree(reussies.get(0).getContentAsString(StandardCharsets.UTF_8))
                .get("identifiant").asString();
        List<String> ouverts = new ArrayList<>(comptesDe(etablissement()));
        ouverts.removeAll(avant);
        assertThat(ouverts).containsExactly(identifiant);
        List<MockHttpServletResponse> refusees = reponses.stream().filter(reponse -> reponse.getStatus() != 200)
                .toList();
        assertThat(refusees).hasSize(7);
        for (MockHttpServletResponse refus : refusees) {
            assertThat(refus.getStatus()).isEqualTo(refusDeReference.getStatus());
            assertThat(refus.getContentAsString(StandardCharsets.UTF_8))
                    .isEqualTo(refusDeReference.getContentAsString(StandardCharsets.UTF_8));
        }
        assertThat(etatDeLInvitationDeLUsager(rita)).isEqualTo("CONSOMMEE");
    }

    @Test
    @DisplayName("quatre essais faux simultanés sont tous comptés : le cinquième, seul, révoque l'invitation")
    default void essaisFauxSimultanes() throws Exception {
        String rita = inscrire();
        Recue recue = inviterLUsager(rita);

        List<MockHttpServletResponse> reponses = simultanement(4,
                () -> activation(recue, "AAAAAAAA", NAISSANCE, adresse()));

        assertThat(reponses).extracting(MockHttpServletResponse::getStatus).containsOnly(403);
        assertThat(etatDeLInvitationDeLUsager(rita)).isEqualTo("ACTIVE");
        lire(activation(recue, "AAAAAAAA", NAISSANCE, adresse()), 403);
        assertThat(etatDeLInvitationDeLUsager(rita)).isEqualTo("REVOQUEE");
    }

    private List<String> actesReussisDe(String auteur) throws Exception {
        List<String> actes = new ArrayList<>();
        lire(comme(get("/api/utilisation/journal?taille=100"), etablissement(), "ROLE_TS_PILOTAGE"), 200)
                .get("elements").forEach(entree -> {
                    if (auteur.equals(entree.get("auteur").asString()) && entree.get("reussi").asBoolean()) {
                        actes.add(entree.path("acte").asString() + " " + entree.path("precision").asString(""));
                    }
                });
        return actes;
    }

    @Test
    @DisplayName("US-645 : la réémission révoque la précédente; activée, elle reprend le compte sous le même "
            + "identifiant et le nouveau mot de passe; un compte suspendu n'est plus réémis; tout est au journal")
    default void reemissionEtReprise() throws Exception {
        String rita = inscrire();
        Recue premiere = inviterLUsager(rita);
        String identifiant = lire(activation(premiere, premiere.code(), NAISSANCE, adresse()), 200)
                .get("identifiant").asString();

        JsonNode remise = lire(infirmiere(post("/api/registre-usagers/" + rita + "/portail/invitations/reemission"))
                .content("{}"), 201);
        Recue reemise = new Recue(remise.get("lienDActivation").asString().substring("/activation#jeton=".length()),
                remise.get("codeDeRemise").asString(), remise.get("invitation").get("identifiant").asString());
        JsonNode reprise = lire(activation(reemise, reemise.code(), NAISSANCE, adresse()), 200);

        assertThat(reprise.get("identifiant").asString()).isEqualTo(identifiant);
        assertThat(lire(connexion(identifiant), 200).get("identifiant").asString()).isEqualTo(rita);
        JsonNode compte = lire(infirmiere(get("/api/registre-usagers/" + rita + "/portail")), 200).get("compte");
        assertThat(compte.get("identifiant").asString()).isEqualTo(identifiant);
        assertThat(compte.get("actif").asBoolean()).isTrue();
        assertThat(actesReussisDe("essai.643.role_ts_intervenant")).anyMatch(acte -> acte.startsWith(
                "REEMETTRE_L_INVITATION"));
        assertThat(actesReussisDe(identifiant)).anyMatch(acte -> acte.startsWith(
                "REPRENDRE_LE_COMPTE_PAR_LA_REEMISSION"));
    }

    @Test
    @DisplayName("US-645 : le second facteur se réinitialise après vérification en personne; sans pièce attestée, "
            + "refus; sans questions, aucun énoncé; l'acte est au journal, avec le mode")
    default void reinitialisationDuSecondFacteur() throws Exception {
        String rita = inscrire();
        Recue recue = inviterLUsager(rita);
        MvcResult resultat = mvc().perform(activation(recue, recue.code(), NAISSANCE, adresse())).andReturn();
        MockHttpSession session = (MockHttpSession) resultat.getRequest().getSession(false);
        String secret = lire(post("/api/activation/second-facteur").session(session), 200).get("secret").asString();
        String code = calculTotp().codePour(secret, Instant.now().getEpochSecond() / CalculTotp.SECONDES_PAR_PAS);
        lire(post("/api/activation/second-facteur/confirmation").session(session)
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("code", code))), 200);
        String reinitialiser = "/api/registre-usagers/" + rita + "/portail/compte/second-facteur/reinitialisation";
        assertThat(lire(infirmiere(get("/api/registre-usagers/" + rita + "/portail")), 200).get("compte")
                .get("secondFacteurConfigure").asBoolean()).isTrue();

        lire(infirmiere(get("/api/registre-usagers/" + rita + "/portail/compte/questions")), 422);
        lire(infirmiere(post(reinitialiser)).content(JSON.writeValueAsString(Map.of("verification", "EN_PERSONNE",
                "pieceVerifiee", false))), 422);
        lire(infirmiere(post(reinitialiser)).content(JSON.writeValueAsString(Map.of("verification", "EN_PERSONNE",
                "pieceVerifiee", true))), 204);

        assertThat(lire(infirmiere(get("/api/registre-usagers/" + rita + "/portail")), 200).get("compte")
                .get("secondFacteurConfigure").asBoolean()).isFalse();
        assertThat(actesReussisDe("essai.643.role_ts_intervenant")).contains(
                "REINITIALISER_LE_SECOND_FACTEUR_DE_L_USAGER vérification d'identité : EN_PERSONNE");
    }
}
