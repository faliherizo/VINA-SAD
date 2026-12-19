package ca.vinaitsolution.telesoin.bdd.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.ReglesOuvertesDEssai;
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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée des échanges entre intervenants et avec les partenaires » (US-581, CE-01 à CE-11).
 *
 * <p>L'identité passe par les en-têtes du profil {@code test-postgres}. Les comptes, l'équipe et les rattachements des
 * partenaires sont écrits en base, propres au scénario; le reste passe par l'API. Les adresses citent des repères que
 * ces étapes remplacent.
 */
public class EtapesDesPointsDEntreeDesEchanges {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private final Map<String, String[]> acteurs = new HashMap<>();
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesEchanges(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                             DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @ParameterType("Mme Gagnon|M. Roy|Mme Tiers|le pilotage|le parc|Julie|Paul")
    public String acteurDesEchanges(String nom) {
        return nom;
    }

    @Etantdonné("un établissement neuf où l'équipe « SAD Est » réunit Mme Gagnon et M. Roy, et où Julie et Paul sont "
            + "rattachés à deux partenaires")
    public void etablissement() throws Exception {
        ici = etablissements.nouveau();
        String suffixe = ici.code().toLowerCase();
        acteur("Mme Gagnon", "essai.gagnon." + suffixe, "ROLE_TS_INTERVENANT", "Marie Gagnon");
        acteur("M. Roy", "essai.roy." + suffixe, "ROLE_TS_INTERVENANT", "Luc Roy");
        acteur("Mme Tiers", "essai.tiers." + suffixe, "ROLE_TS_INTERVENANT", "Ana Tiers");
        acteur("le pilotage", "essai.cote." + suffixe, "ROLE_TS_PILOTAGE", "Paul Côté");
        acteur("Julie", "essai.julie." + suffixe, "ROLE_TS_PARTENAIRE", "Julie Cyr");
        acteur("Paul", "essai.paul." + suffixe, "ROLE_TS_PARTENAIRE", "Paul Lévesque");
        acteurs.put("le parc", new String[]{"essai.parc." + suffixe, "ROLE_TS_PARC"});
        reperes.put("{gagnon}", acteurs.get("Mme Gagnon")[0]);
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'SAD Est', true)", equipe, ici.code());
        for (String membre : new String[]{"Mme Gagnon", "M. Roy"}) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe,
                    acteurs.get(membre)[0]);
        }
        jdbc.update("insert into territoire (code, etablissement, libelle) values ('GASPE', ?, 'RLS de La Côte-de-Gaspé')",
                ici.code());
        String type = valeur("type-de-partenaire");
        // Les règles du type, fermées par défaut (ADR-0141), admettent ici des comptes rattachés.
        executer(comme(post(ReglesOuvertesDEssai.ADRESSE.formatted(type)),
                new String[]{"essai.admin." + suffixe, "ROLE_TS_ADMINISTRATION"}, ici)
                .content(ReglesOuvertesDEssai.corps(jdbc, ici.code())));
        assertThat(reponse.getStatus()).as(corps()).isBetween(200, 299);
        rattacher("EÉSAD de la Côte", acteurs.get("Julie")[0], type);
        rattacher("Autre EÉSAD", acteurs.get("Paul")[0], type);
        reperes.put("{inconnu}", UUID.randomUUID().toString());
    }

    @Etantdonné("le groupe « Comité des plaies » du pilotage, où Mme Gagnon est membre")
    public void groupe() throws Exception {
        appelleAvec("le pilotage", "POST", "/api/echanges/groupes",
                "{\"nom\":\"Comité des plaies\",\"membres\":[\"{gagnon}\"]}");
        statut(201);
        reperes.put("{groupe}", lu().get("fil").asString());
    }

    @Etantdonné("{acteurDesEchanges} invitée au groupe par le pilotage")
    public void invitee(String acteur) throws Exception {
        appelleAvec("le pilotage", "POST", "/api/echanges/fils/{groupe}/participants",
                "{\"compte\":\"" + acteurs.get(acteur)[0] + "\"}");
        statut(201);
    }

    @Etantdonné("{acteurDesEchanges} a écrit {string} au groupe")
    public void aEcrit(String acteur, String texte) throws Exception {
        appelleAvec(acteur, "POST", "/api/echanges/fils/{groupe}/messages", "{\"texte\":\"" + texte + "\"}");
        statut(201);
        reperes.put("{message}", lu().get("identifiant").asString());
    }

    @Quand("{acteurDesEchanges} appelle les échanges en {word} {string}")
    public void appelle(String acteur, String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), acteurs.get(acteur), ici));
    }

    @Quand("{acteurDesEchanges} appelle les échanges en {word} {string} avec {string}")
    public void appelleAvec(String acteur, String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), acteurs.get(acteur), ici).content(remplacer(corps)));
    }

    @Quand("l'intervenante d'un autre établissement appelle les échanges en {word} {string}")
    public void autreEtablissement(String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), acteurs.get("Mme Gagnon"), etablissements.nouveau()));
    }

    @Quand("{acteurDesEchanges} joint au groupe le fichier {string} d'un exécutable")
    public void joindreUnExecutable(String acteur, String nom) throws Exception {
        joindre(acteur, nom, new byte[]{'M', 'Z', (byte) 0x90, 0, 3, 0});
    }

    @Quand("{acteurDesEchanges} joint au groupe le fichier {string} d'un PDF")
    public void joindreUnPdf(String acteur, String nom) throws Exception {
        joindre(acteur, nom, "%PDF-1.7\nCompte rendu de la plaie".getBytes(StandardCharsets.UTF_8));
    }

    private void joindre(String acteur, String nom, byte[] contenu) throws Exception {
        String[] qui = acteurs.get(acteur);
        executer(multipart(remplacer("/api/echanges/fils/{groupe}/messages/avec-pieces"))
                .file(new MockMultipartFile("fichiers", nom, "application/octet-stream", contenu))
                .param("texte", "Voir la pièce")
                .header("X-Telesoin-Utilisateur", qui[0]).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", qui[1]));
    }

    @Alors("les échanges répondent {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(attendu);
        if (attendu == 201 && corps().contains("\"appel\"")) {
            reperes.put("{appel}", lu().get("appel").get("identifiant").asString());
        }
    }

    @Alors("la réponse des échanges contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(corps()).contains(remplacer(texte));
    }

    @Alors("la réponse des échanges ne contient pas {string}")
    public void neContientPas(String texte) throws Exception {
        assertThat(corps()).doesNotContain(remplacer(texte));
    }

    @Alors("aucune pièce d'échange n'est inscrite")
    public void aucunePiece() {
        assertThat(jdbc.queryForObject("select count(*) from piece_d_echange where etablissement = ?", Long.class,
                ici.code())).isZero();
    }

    @Alors("le même fil à deux est rendu")
    public void memeFil() throws Exception {
        String fil = lu().get("fil").asString();
        assertThat(jdbc.queryForObject("select count(*) from fil_d_echange where etablissement = ? and nature = "
                + "'A_DEUX'", Long.class, ici.code())).isOne();
        assertThat(jdbc.queryForObject("select identifiant::text from fil_d_echange where etablissement = ? and "
                + "nature = 'A_DEUX'", String.class, ici.code())).isEqualTo(fil);
    }

    @Alors("le journal porte {string} par Mme Gagnon, précisé par le fil, sans {string}")
    public void journal(String acte, String texte) {
        String precision = jdbc.queryForObject("select precision_de_l_acte from journal_utilisation where "
                + "etablissement = ? and acte = ? and auteur = ? and reussi order by survenu_a desc limit 1", String.class,
                ici.code(), acte, acteurs.get("Mme Gagnon")[0]);
        assertThat(precision).contains(reperes.get("{groupe}")).doesNotContain(texte);
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and "
                + "precision_de_l_acte like ?", Long.class, ici.code(), "%" + texte + "%")).isZero();
    }

    private void acteur(String nom, String compte, String role, String nomAffichage) {
        acteurs.put(nom, new String[]{compte, role});
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                + "empreinte_mot_de_passe, creee_a) values (?, ?, ?, ?, 'empreinte', ?)", compte, compte, ici.code(),
                nomAffichage, LocalDateTime.now(ZoneOffset.UTC));
        jdbc.update("insert into compte_role (compte, role) values (?, ?)", compte, role);
    }

    /** Un partenaire actif du répertoire et ce compte rattaché, inscrits par l'API comme l'établissement le ferait. */
    private void rattacher(String nom, String compte, String type) throws Exception {
        String[] administration = {"essai.admin." + ici.code().toLowerCase(), "ROLE_TS_ADMINISTRATION"};
        executer(comme(post("/api/partenaires"), acteurs.get("le pilotage"), ici).content("{\"nom\":\"" + nom
                + "\",\"type\":\"" + type + "\",\"telephone\":\"418-555-0101\","
                + "\"territoires\":[\"GASPE\"],\"services\":[\"" + valeur("service-offert") + "\"],"
                + "\"responsables\":[{\"nom\":\"Julie Cyr\",\"telephone\":\"418-555-0102\"}]}"));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        String partenaire = lu().get("partenaire").get("identifiant").asString();
        executer(comme(post("/api/partenaires/" + partenaire + "/comptes"), administration, ici)
                .content("{\"compte\":\"" + compte + "\"}"));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
        ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.secondFacteurActif(jdbc, compte);
    }

    /** La première valeur active d'un référentiel; sa lecture la sème pour l'établissement neuf. */
    private String valeur(String type) throws Exception {
        executer(comme(get("/api/referentiels/" + type), acteurs.get("le pilotage"), ici));
        return lu().get(0).get("id").asString();
    }

    private String remplacer(String texte) {
        String resultat = texte;
        for (Map.Entry<String, String> repere : reperes.entrySet()) {
            resultat = resultat.replace(repere.getKey(), repere.getValue());
        }
        if (resultat.contains("{equipe}")) {
            resultat = resultat.replace("{equipe}", filDEquipe());
        }
        return resultat;
    }

    /** Le groupe de l'équipe, ouvert à sa première lecture par l'un de ses membres. */
    private String filDEquipe() {
        try {
            executer(comme(get("/api/echanges"), acteurs.get("Mme Gagnon"), ici));
            for (JsonNode discussion : lu().get("discussions")) {
                if ("EQUIPE".equals(discussion.get("nature").asString())) {
                    reperes.put("{equipe}", discussion.get("identifiant").asString());
                    return discussion.get("identifiant").asString();
                }
            }
        } catch (Exception illisible) {
            throw new IllegalStateException(illisible);
        }
        throw new AssertionError("aucun groupe d'équipe");
    }

    private static AbstractMockHttpServletRequestBuilder<?> requete(String verbe, String adresse) {
        return switch (verbe) {
            case "GET" -> get(adresse);
            case "POST" -> post(adresse);
            case "PUT" -> put(adresse);
            default -> throw new IllegalArgumentException("Verbe non prévu : " + verbe);
        };
    }

    private static AbstractMockHttpServletRequestBuilder<?> comme(AbstractMockHttpServletRequestBuilder<?> requete, String[] acteur,
                                                      IdentifiantEtablissement etablissement) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0])
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", acteur[1])
                .contentType(MediaType.APPLICATION_JSON);
    }

    private void executer(AbstractMockHttpServletRequestBuilder<?> requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode lu() throws Exception {
        return JSON.readTree(corps());
    }

    private String corps() throws Exception {
        return reponse.getContentAsString(StandardCharsets.UTF_8);
    }
}
