package ca.vinaitsolution.telesoin.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.ReglesOuvertesDEssai;
import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.ParameterType;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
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
 * Étapes de « Points d'entrée des partenaires nommés au plan et du plan lu au portail » (US-562, CE-01 à CE-11).
 *
 * <p>L'identité passe par les en-têtes du profil {@code test-postgres}. Les comptes du portail (Julie, Paul) sont écrits
 * en base, propres au scénario; le reste passe par l'API, comme l'établissement le ferait. Les adresses citent des
 * repères que ces étapes remplacent.
 */
public class EtapesDesPointsDEntreeDesPlansPartages {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.role_ts_intervenant";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private final Map<String, String[]> acteurs = new HashMap<>();
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesPlansPartages(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                  DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @ParameterType("le pilotage|l'intervenante|Julie|Paul")
    public String acteurDesPlansPartages(String nom) {
        return nom;
    }

    @Etantdonné("un établissement neuf où le PSI de Louise confie « Hygiène assurée » à l'EÉSAD de la Côte, où Julie "
            + "est rattachée")
    public void etablissement() throws Exception {
        ici = etablissements.nouveau();
        String suffixe = ici.code().toLowerCase();
        acteurs.put("le pilotage", new String[]{"essai.role_ts_pilotage", "ROLE_TS_PILOTAGE"});
        acteurs.put("l'intervenante", new String[]{INTERVENANTE, "ROLE_TS_INTERVENANT"});
        acteurs.put("l'inscription", new String[]{"essai.role_ts_inscription", "ROLE_TS_INSCRIPTION"});
        acteurs.put("l'administration", new String[]{"essai.role_ts_administration", "ROLE_TS_ADMINISTRATION"});
        for (String prenom : List.of("Julie", "Paul")) {
            String compte = "essai." + prenom.toLowerCase() + "." + suffixe;
            compte(compte);
            acteurs.put(prenom, new String[]{compte, "ROLE_TS_PARTENAIRE"});
        }
        reperes.put("{julie}", acteurs.get("Julie")[0]);
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, INTERVENANTE);
        jdbc.update("insert into territoire (code, etablissement, libelle) values ('GASPE', ?, 'RLS de La Côte-de-Gaspé')",
                ici.code());
        reperes.put("{type}", valeur("type-de-partenaire", "EESAD"));
        reperes.put("{service}", valeur("service-offert", "SOINS_INFIRMIERS"));
        regler(ReglesOuvertesDEssai.corps(jdbc, ici.code()).replace("\"DEPOT_DE_PIECES\"]",
                "\"DEPOT_DE_PIECES\",\"PLANS_PARTAGES\"]").replace("\"ECHEANCE\"]", "\"ECHEANCE\",\"PLAN_COMPLET\"]"));
        reperes.put("{eesad}", partenaire("EÉSAD de la Côte"));
        reperes.put("{autre}", partenaire("Autre EÉSAD"));
        rattacher("{eesad}", acteurs.get("Julie")[0]);
        rattacher("{autre}", acteurs.get("Paul")[0]);
        reperes.put("{louise}", usager());
        reperes.put("{psi}", plan("PSI", "PSI de Louise"));
        reperes.put("{pi}", plan("PI", "PI de Louise"));
        reperes.put("{inconnu}", UUID.randomUUID().toString());
        LocalDate aujourdhui = LocalDate.now(TORONTO);
        reperes.put("{aujourdhui}", aujourdhui.toString());
        reperes.put("{dans-un-mois}", aujourdhui.plusMonths(1).toString());
        reperes.put("{dans-deux-ans}", aujourdhui.plusYears(2).toString());
    }

    @Etantdonné("l'EÉSAD de la Côte nommée au PSI")
    public void nommee() throws Exception {
        appelleAvec("l'intervenante", "POST", "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}",
                "{\"partenaire\":\"{eesad}\",\"role\":\"Aide à l'hygiène\"}");
        statut(201);
        reperes.put("{nomination}", lu().get("nominations").get(0).get("identifiant").asString());
    }

    @Etantdonné("le PSI ouvert à l'EÉSAD de la Côte, portée {string}")
    public void ouvert(String portee) throws Exception {
        nommee();
        appelleAvec("l'intervenante", "POST",
                "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}/nominations/{nomination}/acces",
                "{\"portee\":\"" + portee + "\",\"jusquAu\":\"{dans-un-mois}\"}");
        statut(201);
        reperes.put("{acces}", lu().get("nominations").get(0).get("acces").get(0).get("identifiant").asString());
    }

    @Etantdonné("Julie a lu le plan")
    public void julieALu() throws Exception {
        appelle("Julie", "GET", "/api/portail-partenaire/plans/{acces}");
        statut(200);
    }

    @Etantdonné("le type EÉSAD n'ouvre plus que les orientations")
    public void typeFerme() throws Exception {
        regler(ReglesOuvertesDEssai.corps(jdbc, ici.code()).replaceFirst("\"fonctions\":\\[[^]]*]",
                "\"fonctions\":[\"ORIENTATIONS\"]").replace("Règles ouvertes d'essai", "Plans fermés"));
    }

    @Quand("{acteurDesPlansPartages} appelle les plans partagés en {word} {string}")
    public void appelle(String acteur, String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), acteurs.get(acteur), ici));
    }

    @Quand("{acteurDesPlansPartages} appelle les plans partagés en {word} {string} avec {string}")
    public void appelleAvec(String acteur, String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), acteurs.get(acteur), ici).content(remplacer(corps)));
    }

    @Quand("l'intervenante d'un autre établissement appelle les plans partagés en {word} {string}")
    public void autreEtablissement(String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), acteurs.get("l'intervenante"), etablissements.nouveau()));
    }

    @Alors("les plans partagés répondent {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(attendu);
    }

    @Alors("les plans partagés sont refusés")
    public void refuses() throws Exception {
        assertThat(reponse.getStatus()).as(corps()).isBetween(400, 499);
    }

    @Alors("la réponse des plans partagés contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(corps()).contains(remplacer(texte));
    }

    @Alors("la réponse des plans partagés ne contient pas {string}")
    public void neContientPas(String texte) throws Exception {
        assertThat(corps()).doesNotContain(remplacer(texte));
    }

    @Alors("le PSI de Louise n'a toujours qu'une version")
    public void uneVersion() {
        assertThat(jdbc.queryForObject("select count(*) from plan_intervention_version where plan_id = ?", Long.class,
                UUID.fromString(reperes.get("{psi}")))).isOne();
    }

    @Alors("le journal porte {string} par Julie")
    public void journal(String acte) {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and auteur = ? and reussi", Long.class, ici.code(), acte, reperes.get("{julie}"))).isPositive();
    }

    @Alors("la lecture de Julie est consignée au plan de Louise")
    public void lectureConsignee() {
        assertThat(jdbc.queryForObject("select count(*) from consultation_plan_partenaire where etablissement = ? "
                + "and usager_id = ? and plan_id = ? and compte = ? and version = 1", Long.class, ici.code(),
                UUID.fromString(reperes.get("{louise}")), UUID.fromString(reperes.get("{psi}")),
                reperes.get("{julie}"))).isOne();
    }

    private void regler(String corps) throws Exception {
        executer(comme(post(ReglesOuvertesDEssai.ADRESSE.formatted(reperes.get("{type}"))),
                acteurs.get("l'administration"), ici).content(corps));
        assertThat(reponse.getStatus()).as(corps()).isBetween(200, 299);
    }

    private void compte(String compte) {
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                + "empreinte_mot_de_passe, creee_a) values (?, ?, ?, ?, 'empreinte', ?)", compte, compte, ici.code(),
                compte, LocalDateTime.now(ZoneOffset.UTC));
        jdbc.update("insert into compte_role (compte, role) values (?, 'ROLE_TS_PARTENAIRE')", compte);
    }

    private String partenaire(String nom) throws Exception {
        executer(comme(post("/api/partenaires"), acteurs.get("le pilotage"), ici).content(remplacer("{\"nom\":\"" + nom
                + "\",\"type\":\"{type}\",\"telephone\":\"418-555-0101\",\"territoires\":[\"GASPE\"],\"services\":"
                + "[\"{service}\"],\"responsables\":[{\"nom\":\"Julie Cyr\",\"telephone\":\"418-555-0102\"}]}")));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        return lu().get("partenaire").get("identifiant").asString();
    }

    private void rattacher(String partenaire, String compte) throws Exception {
        executer(comme(post(remplacer("/api/partenaires/" + partenaire + "/comptes")), acteurs.get("l'administration"),
                ici).content("{\"compte\":\"" + compte + "\"}"));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        ReglesOuvertesDEssai.secondFacteurActif(jdbc, compte);
    }

    private String usager() throws Exception {
        executer(comme(post("/api/registre-usagers"), acteurs.get("l'inscription"), ici).content(JSON.writeValueAsString(
                Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise", "dateDeNaissance", "1948-03-12",
                        "telephone", "418-555-0148"))));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        return lu().get("identifiant").asString();
    }

    private String plan(String type, String titre) throws Exception {
        Map<String, Object> hygiene = element("Hygiène assurée", "EÉSAD de la Côte");
        Map<String, Object> repas = element("Repas livrés", "Popote roulante");
        executer(comme(post(remplacer("/api/plans-d-intervention/usagers/{louise}")), acteurs.get("l'intervenante"),
                ici).content(JSON.writeValueAsString(Map.of("type", valeur("type-de-plan", type), "titre", titre,
                "contenu", Map.of("enVigueurLe", LocalDate.now(TORONTO).minusDays(1).toString(), "elements",
                        "PSI".equals(type) ? List.of(hygiene, repas) : List.of(sansPartenaire(hygiene)))))));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        return lu().get("identifiant").asString();
    }

    private static Map<String, Object> element(String objectif, String partenaire) {
        return Map.of("problematique", "Maintien à domicile", "objectif", objectif, "moyens", "Visites hebdomadaires",
                "etat", "ACTIF", "responsables", List.of(Map.of("nature", "PARTENAIRE", "libelle", partenaire)));
    }

    private static Map<String, Object> sansPartenaire(Map<String, Object> element) {
        Map<String, Object> copie = new HashMap<>(element);
        copie.remove("responsables");
        return copie;
    }

    private String valeur(String type, String code) throws Exception {
        executer(comme(get("/api/referentiels/" + type), acteurs.get("le pilotage"), ici));
        for (JsonNode valeur : lu()) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    /** Un NAM valide au hasard, pour ne pas heurter un autre scénario. */
    private static String nam() {
        String debut = "TREL%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(51, 63), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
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
            case "PUT" -> put(adresse);
            case "DELETE" -> delete(adresse);
            default -> throw new IllegalArgumentException("Verbe non prévu : " + verbe);
        };
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String[] acteur,
                                                      IdentifiantEtablissement etablissement) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0])
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", acteur[1])
                .contentType(MediaType.APPLICATION_JSON);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode lu() throws Exception {
        return JSON.readTree(corps());
    }

    private String corps() throws Exception {
        return reponse.getContentAsString(StandardCharsets.UTF_8);
    }
}
