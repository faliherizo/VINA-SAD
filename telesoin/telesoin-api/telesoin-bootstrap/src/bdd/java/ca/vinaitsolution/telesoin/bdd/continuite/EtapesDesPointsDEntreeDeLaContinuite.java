package ca.vinaitsolution.telesoin.bdd.continuite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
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
 * Étapes de « Points d'entrée de la continuité des suivis » (US-420, CE-01 à CE-47) et de « Points d'entrée du seuil
 * par type d'absence » (US-584, CE-01 à CE-11).
 *
 * <p>Les requêtes portent l'identité par les en-têtes du profil {@code test-postgres} : la chaîne de
 * sécurité, les permissions et le cloisonnement sont ceux de l'application. Les adresses et les corps citent
 * des repères — {@code {visite}}, {@code {louise}}, {@code {jour}}, {@code {absence}}… — que ces étapes
 * remplacent.
 */
public class EtapesDesPointsDEntreeDeLaContinuite {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final Map<String, String[]> ACTEURS = Map.of(
            "le pilotage", new String[]{"essai.role_ts_pilotage", "ROLE_TS_PILOTAGE"},
            "l'intervenante", new String[]{INTERVENANTE, "ROLE_TS_INTERVENANT"});

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDeLaContinuite(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où une visite chez Louise est assignée à l'intervenante")
    public void etablissementNeuf() throws Exception {
        ici = etablissements.nouveau();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        for (String membre : List.of(INTERVENANTE, "essai.inf.b")) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        reperes.put("{equipe}", equipe.toString());
        LocalDate aujourdHui = LocalDate.now(FUSEAU);
        LocalDate jour = aujourdHui.plusDays(7);
        reperes.put("{aujourdhui}", aujourdHui.toString());
        reperes.put("{jour}", jour.toString());
        reperes.put("{hier}", aujourdHui.minusDays(1).toString());
        reperes.put("{loin}", jour.plusDays(120).toString());
        reperes.put("{inconnue}", UUID.randomUUID().toString());
        reperes.put("{absence}", valeur("motif-de-transfert", "ABSENCE_DE_L_INTERVENANT"));
        reperes.put("{depart}", valeur("motif-de-transfert", "DEPART_DE_L_INTERVENANT"));
        reperes.put("{hospitalisation}", valeur("motif-de-suspension", "HOSPITALISATION"));
        String louise = lire(comme(post("/api/registre-usagers"), ici,
                new String[]{"essai.inscription", "ROLE_TS_INSCRIPTION"}).content(JSON.writeValueAsString(Map.of(
                "nam", nam(), "nom", "Tremblay", "prenom", "Louise", "dateDeNaissance", "1948-03-12",
                "telephone", "418-555-0148")))).get("identifiant").asString();
        reperes.put("{louise}", louise);
        JsonNode planifiee = lire(comme(post("/api/planification/interventions"), ici, ACTEURS.get("le pilotage"))
                .content(JSON.writeValueAsString(Map.of("equipe", equipe.toString(), "usager", louise,
                        "service", valeur("service-offert", "SOINS_INFIRMIERS"),
                        "mode", valeur("mode-d-intervention", "VISITE_A_DOMICILE"),
                        "priorite", valeur("priorite-d-intervention", "REGULIERE"), "lieu", "12, rue des Érables",
                        "dureeMinutes", 45, "fenetreDebut", "10:00", "fenetreFin", "11:00",
                        "premierJour", jour.toString()))));
        String visite = planifiee.get("occurrences").get(0).get("identifiant").asString();
        reperes.put("{visite}", visite);
        lire(comme(post("/api/planification/occurrences/" + visite + "/assignation"), ici, ACTEURS.get("le pilotage"))
                .content(JSON.writeValueAsString(Map.of("intervenants", List.of(INTERVENANTE),
                        "motifDAcceptation", "Horaire non saisi"))));
    }

    /** Un NAM valide, tiré au hasard pour ne pas heurter celui d'un autre scénario. */
    private static String nam() {
        String debut = "CONT%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    @Etantdonné("les services de Louise suspendus dès la visite")
    public void suspendus() throws Exception {
        JsonNode suspension = lire(comme(post(remplacer("/api/planification/usagers/{louise}/suspensions")), ici,
                ACTEURS.get("le pilotage")).content(remplacer("{\"motif\":\"{hospitalisation}\",\"du\":\"{jour}\"}")));
        reperes.put("{suspension}", suspension.get("identifiant").asString());
    }

    @Etantdonné("la charge de l'intervenante transférée en bloc à essai.inf.b")
    public void transferee() throws Exception {
        lire(comme(post("/api/planification/transferts"), ici, ACTEURS.get("le pilotage")).content(remplacer(
                "{\"sortant\":\"" + INTERVENANTE + "\",\"entrant\":\"essai.inf.b\",\"dateDEffet\":\"{aujourdhui}\","
                        + "\"motif\":\"{depart}\",\"motifDAcceptation\":\"Seule disponible\"}")));
    }

    /**
     * Une intervenante qui part, membre de l'équipe de Louise, à qui le PTI de Louise confie un élément actif, et
     * une intervenante qui reçoit, d'une autre équipe (ADR-0058). Chacune a son compte dans l'établissement, comme
     * tout responsable nommé par un plan. Le plan et l'épisode sont écrits tels que leurs dépôts les liraient.
     */
    @Etantdonné("un plan de Louise dont un élément actif est confié à une intervenante qui part")
    public void planConfie() throws Exception {
        String sortante = "essai.sortante-" + ici.code().toLowerCase();
        String entrante = "essai.entrante-" + ici.code().toLowerCase();
        reperes.put("{sortante}", sortante);
        reperes.put("{entrante}", entrante);
        UUID ouest = UUID.randomUUID();
        reperes.put("{ouest}", ouest.toString());
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soins infirmiers Ouest', true)", ouest, ici.code());
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)",
                UUID.fromString(reperes.get("{equipe}")), sortante);
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", ouest, entrante);
        for (String compte : List.of(sortante, entrante)) {
            jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, "
                    + "nom_affichage, empreinte_mot_de_passe, creee_a) values (?, ?, ?, ?, 'empreinte', now())",
                    compte, compte, ici.code(), compte);
        }
        UUID louise = UUID.fromString(reperes.get("{louise}"));
        UUID plan = UUID.randomUUID();
        UUID version = UUID.randomUUID();
        UUID element = UUID.randomUUID();
        reperes.put("{plan}", plan.toString());
        jdbc.update("insert into plan_intervention (identifiant, etablissement, usager_id, type_valeur_id, titre) "
                + "values (?, ?, ?, ?, 'Plan de Louise')", plan, ici.code(), louise,
                UUID.fromString(valeur("type-de-plan", "PTI")));
        jdbc.update("insert into plan_intervention_version (identifiant, plan_id, etablissement, usager_id, numero, "
                + "en_vigueur_le, auteur, enregistree_a) values (?, ?, ?, ?, 1, current_date, ?, now())", version,
                plan, ici.code(), louise, sortante);
        jdbc.update("insert into plan_intervention_element (version_id, etablissement, usager_id, rang, element_cle, "
                + "problematique, objectif, moyens, etat) values (?, ?, ?, 0, ?, 'Plaie au talon', 'Cicatrisation', "
                + "'Pansement aux deux jours', 'ACTIF')", version, ici.code(), louise, element);
        jdbc.update("insert into plan_intervention_responsable (version_id, etablissement, usager_id, element_cle, "
                + "rang, nature, reference, libelle) values (?, ?, ?, ?, 0, 'INTERVENANT', ?, ?)", version, ici.code(),
                louise, element, sortante, sortante);
        UUID episode = UUID.randomUUID();
        jdbc.update("insert into episode_suivi (id, usager_id, etablissement, code_protocole, version_protocole, "
                + "equipe_id, etat, active_a) values (?, ?, ?, 'MPOC', 1, ?, 'ACTIF', now())", episode, louise,
                ici.code(), UUID.fromString(reperes.get("{equipe}")));
        jdbc.update("insert into episode_suivi_transition (id, episode_id, etat, survenue_a, auteur, note) "
                + "values (?, ?, 'ACTIF', now(), ?, 'Activation du suivi')", UUID.randomUUID(), episode, sortante);
    }

    /** Une absence de journées entières, déclarée par le pilotage comme à l'écran des horaires. */
    @Etantdonné("l'intervenante absente pour {string} {int} jours dès la visite")
    public void absente(String type, int jours) throws Exception {
        LocalDate premier = LocalDate.parse(reperes.get("{jour}"));
        lire(comme(post("/api/horaires/intervenants/" + INTERVENANTE + "/absences"), ici, ACTEURS.get("le pilotage"))
                .content(JSON.writeValueAsString(Map.of("type", valeur("type-d-absence", type),
                        "debut", premier.atStartOfDay().toString(),
                        "fin", premier.plusDays(jours).atStartOfDay().toString()))));
    }

    @Etantdonné("la charge de la sortante transférée temporairement à l'entrante jusqu'à la visite")
    public void transfereeTemporairement() throws Exception {
        JsonNode fait = lire(comme(post("/api/planification/transferts"), ici, ACTEURS.get("le pilotage")).content(
                remplacer("{\"sortant\":\"{sortante}\",\"entrant\":\"{entrante}\",\"dateDEffet\":\"{aujourdhui}\","
                        + "\"jusquAu\":\"{jour}\",\"motif\":\"{absence}\",\"motifDAcceptation\":\"Seule disponible\"}")));
        reperes.put("{temporaire}", fait.get("identifiant").asString());
    }

    @Etantdonné("le transfert temporaire rendu")
    public void rendu() throws Exception {
        lire(comme(post(remplacer("/api/planification/transferts/{temporaire}/retour")), ici,
                ACTEURS.get("le pilotage")).content(remplacer("{\"motif\":\"{absence}\"}")));
    }

    @Alors("le plan de Louise nomme la sortante dans sa version {int}")
    public void planRenduALaSortante(int numero) {
        assertThat(jdbc.queryForList("select r.reference from plan_intervention_responsable r "
                + "join plan_intervention_version v on v.identifiant = r.version_id where v.plan_id = ? "
                + "and v.numero = ?", String.class, UUID.fromString(reperes.get("{plan}")), numero))
                .containsExactly(reperes.get("{sortante}"));
    }

    @Alors("le plan de Louise nomme l'intervenante qui reçoit dans sa version {int}")
    public void planConfieALEntrante(int numero) {
        List<String> responsables = jdbc.queryForList("select r.reference from plan_intervention_responsable r "
                + "join plan_intervention_version v on v.identifiant = r.version_id where v.plan_id = ? "
                + "and v.numero = ?", String.class, UUID.fromString(reperes.get("{plan}")), numero);
        assertThat(responsables).containsExactly(reperes.get("{entrante}"));
        assertThat(jdbc.queryForObject("select motif from plan_intervention_version where plan_id = ? and numero = ?",
                String.class, UUID.fromString(reperes.get("{plan}")), numero)).startsWith("Transfert de charge à ");
    }

    @Alors("le suivi de Louise est tenu par l'équipe de l'intervenante qui reçoit")
    public void suiviALEquipeDeLEntrante() {
        UUID louise = UUID.fromString(reperes.get("{louise}"));
        assertThat(jdbc.queryForObject("select equipe_id from episode_suivi where usager_id = ?", UUID.class, louise))
                .isEqualTo(UUID.fromString(reperes.get("{ouest}")));
        assertThat(jdbc.queryForList("select t.note from episode_suivi_transition t join episode_suivi e "
                + "on e.id = t.episode_id where e.usager_id = ? order by t.survenue_a", String.class, louise))
                .last().asString().startsWith("Réattribution à l'équipe ").contains("Retraite");
    }

    @Quand("{qui} appelle la continuité en {word} {string}")
    public void appelle(String[] acteur, String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur));
    }

    @Quand("{qui} appelle la continuité en {word} {string} avec {string}")
    public void appelleAvec(String[] acteur, String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur).content(remplacer(corps)));
    }

    @Quand("le pilotage d'un autre établissement appelle la continuité en {word} {string}")
    public void autreEtablissement(String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), etablissements.nouveau(), ACTEURS.get("le pilotage")));
    }

    @Alors("la continuité répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la réponse de la continuité contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(remplacer(texte));
    }

    @io.cucumber.java.ParameterType("le pilotage|l'intervenante")
    public String[] qui(String nom) {
        return ACTEURS.get(nom);
    }

    private String remplacer(String texte) {
        String resultat = texte;
        for (Map.Entry<String, String> repere : reperes.entrySet()) {
            resultat = resultat.replace(repere.getKey(), repere.getValue());
        }
        return resultat;
    }

    private static MockHttpServletRequestBuilder requete(String verbe, String adresse) {
        return "GET".equals(verbe) ? get(adresse) : post(adresse);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse lue = mvc.perform(requete).andReturn().getResponse();
        assertThat(lue.getStatus()).as("lecture préparatoire : " + lue.getContentAsString(StandardCharsets.UTF_8))
                .isBetween(200, 299);
        return JSON.readTree(lue.getContentAsString(StandardCharsets.UTF_8));
    }

    private String valeur(String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, ACTEURS.get("le pilotage")))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String[] acteur) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0])
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", acteur[1])
                .contentType(MediaType.APPLICATION_JSON);
    }
}
