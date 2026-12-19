package ca.vinaitsolution.telesoin.bdd.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tournee.NoteSigneeHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.SignatureHorsLigne;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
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
 * Étapes de « Points d'entrée de la tournée hors ligne » (US-406, US-407, CE-01 à CE-11) et de la note signée hors
 * ligne (US-555, CE-01 à CE-06).
 *
 * <p>L'identité passe par les en-têtes du profil {@code test-postgres}. Les visites d'hier et d'aujourd'hui, de
 * 9 h à 10 h à Toronto, sont écrites en base comme la planification l'aurait fait (lot E2). Les acteurs sont ceux
 * du type de paramètre {@code {acteur}} des étapes de la planification; les adresses et corps citent des repères
 * que ces étapes remplacent.
 */
public class EtapesDesPointsDEntreeDeLaTournee {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final String PILOTE = "essai.role_ts_pilotage";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private IdentifiantEtablissement ici;
    private String louise;
    private UUID equipe;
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
        louise = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8)).get("identifiant").asString();
        equipe = UUID.randomUUID();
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

    /**
     * Addenda 1 Q24 (US-555, ADR-0171) : un suivi ouvert pour Louise, et deux lots d'une note de la visite d'hier
     * signée comme l'appareil la signe — {@code {note-signee}} intacte, {@code {note-alteree}} dont le texte a changé
     * après la signature.
     */
    @Etantdonné("Louise suivie par l'équipe, et sa note de la visite d'hier signée hors ligne par l'intervenante")
    public void noteSignee() throws Exception {
        jdbc.update("insert into episode_suivi (id, usager_id, etablissement, code_protocole, version_protocole, "
                + "equipe_id, etat, active_a) values (?, ?, ?, 'MPOC', 1, ?, 'ACTIF', now())", UUID.randomUUID(),
                UUID.fromString(louise), ici.code(), equipe);
        String type = premiereValeur("type-d-intervention");
        reperes.put("{note-signee}", lotSigne(type, "Bain donné, peau intacte.", "Bain donné, peau intacte."));
        reperes.put("{note-alteree}", lotSigne(type, "Bain donné.", "Bain donné, plaie au talon."));
    }

    private String lotSigne(String type, String texteSigne, String texteEnvoye) throws Exception {
        UUID occurrence = UUID.fromString(reperes.get("{hier}"));
        Instant realiseeA = Instant.now().minusSeconds(86_400).truncatedTo(ChronoUnit.MILLIS);
        Instant signeeA = Instant.now().minusSeconds(600).truncatedTo(ChronoUnit.MILLIS);
        String empreinte = EmpreinteDuContenu.de(new NoteSigneeHorsLigne(occurrence, UUID.fromString(type), 45,
                realiseeA, texteSigne, SignatureHorsLigne.de(INTERVENANTE, signeeA, "0".repeat(64)))
                .contenuCanonique()).hex();
        return JSON.writeValueAsString(Map.of("saisies", List.of(Map.of("identifiantClient",
                UUID.randomUUID().toString(), "nature", "NOTE_D_INTERVENTION", "occurrence", occurrence.toString(),
                "versionAttendue", 0, "saisieA", signeeA.toString(), "note", Map.of("type", type, "resume",
                        texteEnvoye, "dureeMinutes", 45, "realiseeA", realiseeA.toString(), "signature",
                        Map.of("signataire", INTERVENANTE, "signeeA", signeeA.toString(), "empreinte",
                                empreinte))))));
    }

    @Quand("une collègue intervenante appelle la tournée en POST {string} avec {string}")
    public void collegue(String adresse, String corps) throws Exception {
        executer(comme(post(remplacer(adresse)), ici, new String[]{"essai.collegue", "ROLE_TS_INTERVENANT"})
                .content(remplacer(corps)));
    }

    @Alors("l'attestation de la note signée est conservée au dossier de Louise")
    public void attestationConservee() {
        assertThat(jdbc.queryForList("select a.signataire from signature_de_note_hors_ligne a join note_intervention n "
                + "on n.identifiant = a.note_id where a.etablissement = ? and a.usager_id = ?", String.class,
                ici.code(), UUID.fromString(louise))).containsExactly(INTERVENANTE);
    }

    @Alors("aucune note n'est consignée au dossier de Louise")
    public void aucuneNote() {
        assertThat(jdbc.queryForObject("select count(*) from note_intervention where etablissement = ? and "
                + "usager_id = ?", Integer.class, ici.code(), UUID.fromString(louise))).isZero();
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

    @Quand("l'intervenante d'un établissement sans le module « terrain » appelle la tournée en {word} {string} avec {string}")
    public void sansLeModuleAvec(String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), etablissements.nouveauSans("terrain"),
                new String[]{INTERVENANTE, "ROLE_TS_INTERVENANT"}).content(remplacer(corps)));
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
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private String premiereValeur(String type) throws Exception {
        executer(comme(get("/api/referentiels/" + type), ici, new String[]{PILOTE, "ROLE_TS_PILOTAGE"}));
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8)).get(0).get("id").asString();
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
