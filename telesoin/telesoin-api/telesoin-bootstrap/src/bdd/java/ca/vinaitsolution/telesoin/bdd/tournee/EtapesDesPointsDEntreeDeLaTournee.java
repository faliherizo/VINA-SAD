package ca.vinaitsolution.telesoin.bdd.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée de la tournée hors ligne » (US-406, US-407, CE-01 à CE-11).
 *
 * <p>L'identité passe par les en-têtes du profil {@code test-postgres}. Les visites d'hier et d'aujourd'hui, de
 * 9 h à 10 h à Toronto, sont écrites en base comme la planification l'aurait fait (lot E2). Les acteurs sont ceux
 * du type de paramètre {@code {acteur}} des étapes de la planification; les adresses et corps citent des repères
 * que ces étapes remplacent.
 */
public class EtapesDesPointsDEntreeDeLaTournee {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final String PILOTE = "essai.role_ts_pilotage";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private IdentifiantEtablissement ici;
    private String louise;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDeLaTournee(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                             DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où Louise est visitée hier et aujourd'hui par l'intervenante")
    public void louiseVisitee() throws Exception {
        ici = etablissements.nouveau();
        executer(comme(post("/api/registre-usagers"), ici, new String[]{"essai.inscription", "ROLE_TS_INSCRIPTION"})
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))));
        louise = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8)).get("identifiant").asText();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        for (String membre : List.of(INTERVENANTE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        LocalDate aujourdHui = LocalDate.now(TORONTO);
        reperes.put("{aujourdhui}", visite(equipe, aujourdHui).toString());
        reperes.put("{hier}", visite(equipe, aujourdHui.minusDays(1)).toString());
        reperes.put("{jour-hier}", aujourdHui.minusDays(1).toString());
        reperes.put("{realise}", valeur("statut-de-realisation", "REALISE"));
        reperes.put("{client}", UUID.randomUUID().toString());
        reperes.put("{inconnue}", UUID.randomUUID().toString());
        reperes.put("{maintenant}", Instant.now().minusSeconds(600).toString());
    }

    private UUID visite(UUID equipe, LocalDate jour) throws Exception {
        LocalDateTime debut = LocalDateTime.ofInstant(jour.atTime(9, 0).atZone(TORONTO).toInstant(), ZoneOffset.UTC);
        UUID intervention = UUID.randomUUID();
        UUID usager = UUID.fromString(louise);
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, creee_par, creee_a) values (?, ?, ?, ?, ?, ?, ?, 'Domicile', 60, '09:00', "
                + "'10:00', ?, ?, ?)", intervention, ici.code(), equipe, usager,
                UUID.fromString(valeur("service-offert", "SOINS_INFIRMIERS")),
                UUID.fromString(valeur("mode-d-intervention", "VISITE_A_DOMICILE")),
                UUID.fromString(valeur("priorite-d-intervention", "REGULIERE")), jour, PILOTE, debut.minusDays(7));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence,
                intervention, ici.code(), equipe, usager, jour, debut, debut.plusHours(1));
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a) values (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), occurrence,
                ici.code(), usager, INTERVENANTE, PILOTE, debut.minusDays(1));
        return occurrence;
    }

    @Etantdonné("la visite d'hier chez Louise déjà confirmée par l'intervenante")
    public void dejaConfirmee() throws Exception {
        executer(comme(post(remplacer("/api/services-rendus/occurrences/{hier}")), ici,
                new String[]{INTERVENANTE, "ROLE_TS_INTERVENANT"}).content(remplacer("{\"mode\":\"PAR_L_INTERVENANT\","
                + "\"statut\":\"{realise}\",\"debut\":\"{jour-hier}T09:00\",\"fin\":\"{jour-hier}T09:50\"}")));
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(201);
    }

    @Quand("{acteur} appelle la tournée en {word} {string}")
    public void appelle(String[] acteur, String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur));
    }

    @Quand("{acteur} appelle la tournée en {word} {string} avec {string}")
    public void appelleAvec(String[] acteur, String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur).content(remplacer(corps)));
    }

    @Quand("l'intervenante d'un établissement sans le module « terrain » appelle la tournée en {word} {string}")
    public void sansLeModule(String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), etablissements.nouveauSans("terrain"),
                new String[]{INTERVENANTE, "ROLE_TS_INTERVENANT"}));
    }

    @Alors("la tournée répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la réponse de la tournée contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(remplacer(texte));
    }

    @Alors("la réponse de la tournée ne contient pas {string}")
    public void neContientPas(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).doesNotContain(texte);
    }

    @Alors("une tâche de réconciliation est ouverte pour Louise")
    public void tacheOuverte() {
        assertThat(jdbc.queryForList("select origine from tache where etablissement = ? and usager_id = ?",
                String.class, ici.code(), UUID.fromString(louise))).containsExactly("SYNCHRONISATION");
    }

    private static String nam() {
        String debut = "TOUR%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String valeur(String type, String code) throws Exception {
        executer(comme(get("/api/referentiels/" + type), ici, new String[]{PILOTE, "ROLE_TS_PILOTAGE"}));
        for (JsonNode valeur : JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8))) {
            if (valeur.get("code").asText().equals(code)) {
                return valeur.get("id").asText();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private String remplacer(String texte) {
        String resultat = texte;
        for (Map.Entry<String, String> repere : reperes.entrySet()) {
            resultat = resultat.replace(repere.getKey(), repere.getValue());
        }
        return resultat;
    }

    private static MockHttpServletRequestBuilder requete(String verbe, String adresse) {
        return switch (verbe) {
            case "GET" -> get(adresse);
            case "POST" -> post(adresse);
            default -> throw new IllegalArgumentException("Verbe non prévu : " + verbe);
        };
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String[] acteur) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0])
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", acteur[1])
                .contentType(MediaType.APPLICATION_JSON);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }
}
