package ca.vinaitsolution.telesoin.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée des partenaires, du portail et des mandats » (US-424, CE-01 à CE-18).
 *
 * <p>L'identité passe par les en-têtes du profil {@code test-postgres}. Les comptes du portail (Julie, Paul, Léa)
 * et le compte sans rôle partenaire sont écrits en base, propres au scénario; la demande de Louise, le mandat
 * d'hier et la visite le sont comme les modules des demandes et de la planification les auraient écrits. Les
 * adresses citent des repères que ces étapes remplacent.
 */
public class EtapesDesPointsDEntreeDesPartenaires {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final String PILOTE = "essai.role_ts_pilotage";
    private static final String INTERVENANTE = "essai.role_ts_intervenant";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private final Map<String, String[]> acteurs = new HashMap<>();
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesPartenaires(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @ParameterType("le pilotage|l'intervenante|l'inscription|l'administration|Julie|Paul|Léa")
    public String acteurDesPartenaires(String nom) {
        return nom;
    }

    @Etantdonné("un établissement neuf où la demande de Louise est orientée vers l'EÉSAD de la Côte, où Julie est rattachée")
    public void etablissement() throws Exception {
        ici = etablissements.nouveau();
        String code = ici.code();
        String suffixe = code.toLowerCase();
        acteurs.put("le pilotage", new String[]{PILOTE, "ROLE_TS_PILOTAGE"});
        acteurs.put("l'intervenante", new String[]{INTERVENANTE, "ROLE_TS_INTERVENANT"});
        acteurs.put("l'inscription", new String[]{"essai.role_ts_inscription", "ROLE_TS_INSCRIPTION"});
        acteurs.put("l'administration", new String[]{"essai.role_ts_administration", "ROLE_TS_ADMINISTRATION"});
        for (String prenom : new String[]{"Julie", "Paul", "Léa"}) {
            String compte = "essai." + prenom.toLowerCase().replace('é', 'e') + "." + suffixe;
            compte(compte, "ROLE_TS_PARTENAIRE");
            acteurs.put(prenom, new String[]{compte, "ROLE_TS_PARTENAIRE"});
        }
        reperes.put("{lea}", acteurs.get("Léa")[0]);
        reperes.put("{sans-role}", "essai.sans-role." + suffixe);
        compte(reperes.get("{sans-role}"), "ROLE_TS_INTERVENANT");

        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, code);
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, INTERVENANTE);
        jdbc.update("insert into territoire (code, etablissement, libelle) values ('GASPE', ?, 'RLS de La Côte-de-Gaspé')",
                code);
        reperes.put("{equipe}", equipe.toString());
        reperes.put("{type}", valeur("type-de-partenaire", "EESAD"));
        executer(comme(post(ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.ADRESSE.formatted(reperes.get("{type}"))),
                acteurs.get("l'administration")).content(ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.corps(jdbc,
                code)));
        reperes.put("{service}", valeur("service-offert", "SOINS_INFIRMIERS"));
        reperes.put("{ecart}", valeur("nature-de-signalement-partenaire", "ECART"));
        reperes.put("{realise}", valeur("statut-de-realisation", "REALISE"));
        reperes.put("{inconnu}", UUID.randomUUID().toString());

        reperes.put("{partenaire}", partenaire("EÉSAD de la Côte"));
        reperes.put("{autre}", partenaire("Autre EÉSAD"));
        rattacher("{partenaire}", acteurs.get("Julie")[0]);
        rattacher("{autre}", acteurs.get("Paul")[0]);
        executer(comme(get(remplacer("/api/partenaires/{partenaire}")), acteurs.get("le pilotage")));
        reperes.put("{rattachement}", lu().get("comptes").get(0).get("identifiant").asString());

        UUID demande = UUID.randomUUID();
        UUID louise = usager();
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, "
                + "version_du_cycle) values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, 'RECUE', 'NOUVELLE', 1)", demande,
                code, louise, UUID.fromString(reperes.get("{service}")), UUID.fromString(premiere("provenance-de-demande")),
                UUID.fromString(premiere("priorite-de-demande")), LocalDateTime.now(ZoneOffset.UTC).minusDays(3), equipe);
        reperes.put("{demande}", demande.toString());
        reperes.put("{louise}", louise.toString());
        executer(comme(post(remplacer("/api/demandes/{demande}/orientations")), acteurs.get("l'intervenante"))
                .content(remplacer("{\"partenaire\":\"{partenaire}\",\"motif\":\"Soins de plaie par l'EÉSAD\"}")));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        reperes.put("{orientation}", lu().get("identifiant").asString());
    }

    @Etantdonné("Julie a accepté l'orientation")
    public void accepte() throws Exception {
        executer(comme(post(remplacer("/api/portail-partenaire/orientations/{orientation}/reponse")),
                acteurs.get("Julie")).content("{\"statut\":\"ACCEPTEE\"}"));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(200);
        reperes.put("{mandat}", lu().get("mandats").get(0).get("identifiant").asString());
    }

    @Etantdonné("Julie a écrit et signalé un écart sur le mandat")
    public void ecritEtSignale() throws Exception {
        executer(comme(post(remplacer("/api/portail-partenaire/mandats/{mandat}/messages")), acteurs.get("Julie"))
                .content("{\"texte\":\"Première visite faite.\"}"));
        executer(comme(post(remplacer("/api/portail-partenaire/mandats/{mandat}/signalements")), acteurs.get("Julie"))
                .content(remplacer("{\"nature\":\"{ecart}\",\"description\":\"Usager absent au domicile\"}")));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        reperes.put("{signalement}", lu().get("mandats").get(0).get("signalements").get(0).get("identifiant").asString());
    }

    /** Écrit comme l'acceptation l'aurait fait hier : la visite d'aujourd'hui tombe pendant le mandat. */
    @Etantdonné("un mandat confié hier à l'EÉSAD de la Côte sur la demande de Louise")
    public void mandatDHier() {
        UUID entente = jdbc.queryForObject("select identifiant from entente_partenaire where partenaire_id = ?",
                UUID.class, UUID.fromString(reperes.get("{partenaire}")));
        jdbc.update("insert into mandat_partenaire (identifiant, etablissement, partenaire_id, entente_id, "
                + "orientation_id, demande_id, usager_id, equipe_id, service_valeur_id, accepte_par, confie_le) values "
                + "(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), ici.code(),
                UUID.fromString(reperes.get("{partenaire}")), entente, UUID.randomUUID(),
                UUID.fromString(reperes.get("{demande}")), UUID.fromString(reperes.get("{louise}")),
                UUID.fromString(reperes.get("{equipe}")), UUID.fromString(reperes.get("{service}")),
                acteurs.get("Julie")[0], LocalDateTime.now(ZoneOffset.UTC).minusDays(1));
    }

    @Etantdonné("une visite d'il y a deux heures planifiée sur la demande de Louise")
    public void visite() throws Exception {
        Instant debut = Instant.now().minus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES);
        LocalDate jour = LocalDate.ofInstant(debut, TORONTO);
        UUID intervention = UUID.randomUUID();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, demande_service_id, creee_par, creee_a) values (?, ?, ?, ?, ?, ?, ?, "
                + "'Domicile', 60, '00:00', '23:59', ?, ?, ?, ?)", intervention, ici.code(),
                UUID.fromString(reperes.get("{equipe}")), UUID.fromString(reperes.get("{louise}")),
                UUID.fromString(reperes.get("{service}")), UUID.fromString(valeur("mode-d-intervention",
                        "VISITE_A_DOMICILE")), UUID.fromString(valeur("priorite-d-intervention", "REGULIERE")), jour,
                UUID.fromString(reperes.get("{demande}")), PILOTE, LocalDateTime.now(ZoneOffset.UTC).minusDays(2));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence, intervention,
                ici.code(), UUID.fromString(reperes.get("{equipe}")), UUID.fromString(reperes.get("{louise}")), jour,
                LocalDateTime.ofInstant(debut, ZoneOffset.UTC),
                LocalDateTime.ofInstant(debut.plus(1, ChronoUnit.HOURS), ZoneOffset.UTC));
        LocalDateTime local = LocalDateTime.ofInstant(debut, TORONTO);
        reperes.put("{occurrence}", occurrence.toString());
        reperes.put("{debut}", local.toString());
        reperes.put("{fin}", local.plusMinutes(50).toString());
    }

    @Quand("{acteurDesPartenaires} appelle les partenaires en {word} {string}")
    public void appelle(String acteur, String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), acteurs.get(acteur)));
    }

    @Quand("{acteurDesPartenaires} appelle les partenaires en {word} {string} avec {string}")
    public void appelleAvec(String acteur, String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), acteurs.get(acteur)).content(remplacer(corps)));
    }

    @Quand("le pilotage d'un autre établissement appelle les partenaires en {word} {string}")
    public void autreEtablissement(String verbe, String adresse) throws Exception {
        executer(requete(verbe, remplacer(adresse)).header("X-Telesoin-Utilisateur", PILOTE)
                .header("X-Telesoin-Etablissement", etablissements.nouveau().code())
                .header("X-Telesoin-Roles", "ROLE_TS_PILOTAGE").contentType(MediaType.APPLICATION_JSON));
    }

    @Alors("les partenaires répondent {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(attendu);
    }

    @Alors("la réponse des partenaires contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(corps()).contains(remplacer(texte));
    }

    private void compte(String compte, String role) {
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                + "empreinte_mot_de_passe, creee_a) values (?, ?, ?, ?, 'empreinte', ?)", compte, compte, ici.code(),
                compte, LocalDateTime.now(ZoneOffset.UTC));
        jdbc.update("insert into compte_role (compte, role) values (?, ?)", compte, role);
    }

    private String partenaire(String nom) throws Exception {
        executer(comme(post("/api/partenaires"), acteurs.get("le pilotage")).content(remplacer("{\"nom\":\"" + nom
                + "\",\"type\":\"{type}\",\"telephone\":\"418-555-0101\",\"territoires\":[\"GASPE\"],\"services\":"
                + "[\"{service}\"],\"responsables\":[{\"nom\":\"Julie Cyr\",\"telephone\":\"418-555-0102\"}]}")));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        String identifiant = lu().get("partenaire").get("identifiant").asString();
        executer(comme(post("/api/partenaires/" + identifiant + "/ententes"), acteurs.get("le pilotage"))
                .content(remplacer("{\"reference\":\"C-2027-01\",\"services\":[\"{service}\"],\"debut\":\""
                        + LocalDate.now(TORONTO).minusDays(30) + "\"}")));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        return identifiant;
    }

    private void rattacher(String partenaire, String compte) throws Exception {
        executer(comme(post(remplacer("/api/partenaires/" + partenaire + "/comptes")), acteurs.get("l'administration"))
                .content("{\"compte\":\"" + compte + "\"}"));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.secondFacteurActif(jdbc, compte);
    }

    private UUID usager() throws Exception {
        executer(comme(post("/api/registre-usagers"), acteurs.get("l'inscription")).content(JSON.writeValueAsString(
                Map.of("nam", "TREL" + nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        return UUID.fromString(lu().get("identifiant").asString());
    }

    /** Huit chiffres d'un NAM valide après les quatre lettres, au hasard pour ne pas heurter un autre scénario. */
    private static String nam() {
        java.util.concurrent.ThreadLocalRandom hasard = java.util.concurrent.ThreadLocalRandom.current();
        String debut = "%02d%02d%02d".formatted(hasard.nextInt(50, 100), hasard.nextInt(1, 13), hasard.nextInt(1, 29));
        return java.util.stream.IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(candidat -> {
                    try {
                        new ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie("TREL" + candidat);
                        return true;
                    } catch (RuntimeException invalide) {
                        return false;
                    }
                }).findFirst().orElseThrow();
    }

    private String valeur(String type, String code) throws Exception {
        executer(comme(get("/api/referentiels/" + type), new String[]{PILOTE, "ROLE_TS_PILOTAGE"}));
        for (JsonNode valeur : lu()) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private String premiere(String type) throws Exception {
        executer(comme(get("/api/referentiels/" + type), new String[]{PILOTE, "ROLE_TS_PILOTAGE"}));
        return lu().get(0).get("id").asString();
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

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String[] acteur) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0])
                .header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", acteur[1])
                .contentType(MediaType.APPLICATION_JSON);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private String corps() throws Exception {
        return reponse.getContentAsString(StandardCharsets.UTF_8);
    }

    private JsonNode lu() throws Exception {
        return JSON.readTree(corps());
    }
}
