package ca.vinaitsolution.telesoin.bdd.signature;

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
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée de la signature des documents cliniques » (US-408, CE-01 à CE-29) et du « circuit de
 * signatures par groupes ordonnés » (US-556, CE-01 à CE-09), dans
 * l'application démarrée sur PostgreSQL : l'identité passe par les en-têtes du profil {@code test-postgres}.
 * La version de plan est écrite en base, comme la fixture des essais sur PostgreSQL.
 */
public class EtapesDesPointsDEntreeDesSignatures {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String AUTRICE = "inf.bdd";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private UUID usager;
    private UUID plan;
    private UUID typeDePlan;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesSignatures(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                               DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où {string} a rédigé une version de plan pour un usager")
    public void etablissement(String autrice) {
        ici = etablissements.nouveau();
        usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Gagnon', 'Paul', ?, 'DOSSIER_CLINIQUE', ?, 'essai')",
                usager, ici.code(), nam(),
                java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)), Timestamp.from(Instant.now()));
        UUID type = UUID.randomUUID();
        typeDePlan = type;
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'type-de-plan', 'PTI-BDD', null, 99, true)", type, ici.code());
        // La matrice des signatures lit les types de plan, libellés compris (ADR-0173).
        jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) values (?, 'fr-CA', 'PTI d''essai')",
                type);
        plan = UUID.randomUUID();
        jdbc.update("insert into plan_intervention (identifiant, etablissement, usager_id, type_valeur_id, titre) "
                + "values (?, ?, ?, ?, 'PTI')", plan, ici.code(), usager, type);
        UUID version = UUID.randomUUID();
        jdbc.update("insert into plan_intervention_version (identifiant, plan_id, etablissement, usager_id, numero, "
                + "en_vigueur_le, auteur, enregistree_a) values (?, ?, ?, ?, 1, ?, ?, ?)", version, plan, ici.code(),
                usager, LocalDate.now(ZoneId.of("America/Toronto")), autrice, Timestamp.from(Instant.now()));
        jdbc.update("insert into plan_intervention_element (version_id, etablissement, usager_id, rang, element_cle, "
                + "problematique, objectif, moyens, etat) values (?, ?, ?, 1, ?, 'Plaie', 'Plaie refermée', "
                + "'Pansement', 'ACTIF')", version, ici.code(), usager, UUID.randomUUID());
    }

    @Etantdonné("une règle exige la cosignature par {string}")
    public void cosignature(String role) throws Exception {
        publier("version-de-plan", "Cosignature", role, null);
        statut(201);
    }

    @Etantdonné("une règle exige l'approbation par {string}")
    public void approbation(String role) throws Exception {
        publier("version-de-plan", "Approbation", null, role);
        statut(201);
    }

    @Etantdonné("{string} a signé le plan")
    public void aSigne(String qui) throws Exception {
        signe(qui);
        statut(200);
    }

    @Etantdonné("le pilotage a approuvé le plan")
    public void aApprouve() throws Exception {
        pilotageApprouve();
        statut(200);
    }

    @Etantdonné("le pilotage a refusé la cosignature au motif {string}")
    public void aRefuse(String motif) throws Exception {
        pilotageRefuse(motif);
        statut(200);
    }

    @Quand("{string} lit l'état de signature du plan")
    public void lit(String qui) throws Exception {
        executer(comme(get(document("version-de-plan", versionDuPlan())), ici, qui, "ROLE_TS_INTERVENANT"));
    }

    @Quand("{string} lit l'état de signature d'un usager mal formé")
    public void usagerMalForme(String qui) throws Exception {
        executer(comme(get("/api/signatures/usagers/pas-un-uuid/documents/version-de-plan/" + versionDuPlan()), ici,
                qui, "ROLE_TS_INTERVENANT"));
    }

    @Quand("l'inscription lit l'état de signature du plan")
    public void inscriptionLit() throws Exception {
        executer(comme(get(document("version-de-plan", versionDuPlan())), ici, "ins.bdd", "ROLE_TS_INSCRIPTION"));
    }

    @Quand("une intervenante d'un autre établissement lit l'état de signature du plan")
    public void autreEtablissementLit() throws Exception {
        executer(comme(get(document("version-de-plan", versionDuPlan())), etablissements.nouveau(), AUTRICE,
                "ROLE_TS_INTERVENANT"));
    }

    @Quand("{string} vérifie la signature du plan")
    public void verifie(String qui) throws Exception {
        executer(comme(get(document("version-de-plan", versionDuPlan()) + "/verification"), ici, qui,
                "ROLE_TS_INTERVENANT"));
    }

    @Quand("l'inscription vérifie la signature du plan")
    public void inscriptionVerifie() throws Exception {
        executer(comme(get(document("version-de-plan", versionDuPlan()) + "/verification"), ici, "ins.bdd",
                "ROLE_TS_INSCRIPTION"));
    }

    @Quand("une intervenante d'un autre établissement vérifie la signature du plan")
    public void autreEtablissementVerifie() throws Exception {
        executer(comme(get(document("version-de-plan", versionDuPlan()) + "/verification"), etablissements.nouveau(),
                AUTRICE, "ROLE_TS_INTERVENANT"));
    }

    @Quand("{string} signe le plan")
    public void signe(String qui) throws Exception {
        executer(comme(post(document("version-de-plan", versionDuPlan()) + "/signature"), ici, qui,
                "ROLE_TS_INTERVENANT"));
    }

    @Quand("le pilotage signe le plan")
    public void pilotageSigne() throws Exception {
        executer(pilotage(post(document("version-de-plan", versionDuPlan()) + "/signature"), ici));
    }

    @Quand("{string} signe un document de type {string}")
    public void signeUnType(String qui, String type) throws Exception {
        executer(comme(post(document(type, versionDuPlan()) + "/signature"), ici, qui, "ROLE_TS_INTERVENANT"));
    }

    @Quand("le pilotage cosigne le plan")
    public void pilotageCosigne() throws Exception {
        executer(pilotage(post(document("version-de-plan", versionDuPlan()) + "/cosignature"), ici));
    }

    @Quand("{string} cosigne le plan")
    public void cosigne(String qui) throws Exception {
        executer(comme(post(document("version-de-plan", versionDuPlan()) + "/cosignature"), ici, qui,
                "ROLE_TS_INTERVENANT"));
    }

    @Quand("le pilotage cosigne une version inexistante")
    public void cosigneInexistante() throws Exception {
        executer(pilotage(post(document("version-de-plan", plan + "-v9") + "/cosignature"), ici));
    }

    @Quand("le pilotage approuve le plan")
    public void pilotageApprouve() throws Exception {
        executer(pilotage(post(document("version-de-plan", versionDuPlan()) + "/approbation"), ici));
    }

    @Quand("l'inscription approuve le plan")
    public void inscriptionApprouve() throws Exception {
        executer(comme(post(document("version-de-plan", versionDuPlan()) + "/approbation"), ici, "ins.bdd",
                "ROLE_TS_INSCRIPTION"));
    }

    @Quand("le pilotage d'un autre établissement approuve le plan")
    public void autreEtablissementApprouve() throws Exception {
        executer(pilotage(post(document("version-de-plan", versionDuPlan()) + "/approbation"),
                etablissements.nouveau()));
    }

    @Quand("le pilotage refuse la cosignature au motif {string}")
    public void pilotageRefuse(String motif) throws Exception {
        executer(pilotage(post(document("version-de-plan", versionDuPlan()) + "/refus"), ici)
                .content(refus(motif)));
    }

    @Quand("l'inscription refuse la cosignature au motif {string}")
    public void inscriptionRefuse(String motif) throws Exception {
        executer(comme(post(document("version-de-plan", versionDuPlan()) + "/refus"), ici, "ins.bdd",
                "ROLE_TS_INSCRIPTION").content(refus(motif)));
    }

    @Quand("le pilotage refuse la cosignature d'un document de type {string}")
    public void refuseUnType(String type) throws Exception {
        executer(pilotage(post(document(type, versionDuPlan()) + "/refus"), ici).content(refus("Motif")));
    }

    @Quand("le pilotage lit sa file de signatures")
    public void pilotageLitSaFile() throws Exception {
        executer(pilotage(get("/api/signatures/a-traiter"), ici));
    }

    @Quand("l'inscription lit sa file de signatures")
    public void inscriptionLitSaFile() throws Exception {
        executer(comme(get("/api/signatures/a-traiter"), ici, "ins.bdd", "ROLE_TS_INSCRIPTION"));
    }

    @Quand("l'administration lit les règles de signature")
    public void administrationLit() throws Exception {
        executer(comme(get("/api/signatures/regles"), ici, "admin.bdd", "ROLE_TS_ADMINISTRATION"));
    }

    @Quand("{string} lit les règles de signature")
    public void litLesRegles(String qui) throws Exception {
        executer(comme(get("/api/signatures/regles"), ici, qui, "ROLE_TS_INTERVENANT"));
    }

    @Quand("l'administration publie une règle pour {string} au motif {string}")
    public void publie(String type, String motif) throws Exception {
        publier(type, motif, "PILOTAGE", null);
    }

    @Quand("{string} publie une règle pour {string}")
    public void intervenantePublie(String qui, String type) throws Exception {
        executer(comme(post("/api/signatures/regles"), ici, qui, "ROLE_TS_INTERVENANT")
                .content(regle(type, "Motif", null, null)));
    }

    @Etantdonné("le circuit du type de plan du plan exige {int} cosignatures par {string}")
    public void circuitExige(int nombre, String role) throws Exception {
        publierLeCircuit(typeDePlan.toString(), "COSIGNATURE", "ROLE", role, nombre);
        statut(201);
    }

    @Quand("l'administration publie pour le type de plan du plan un circuit de {int} cosignatures par {string}")
    public void publieLeCircuit(int nombre, String role) throws Exception {
        publierLeCircuit(typeDePlan.toString(), "COSIGNATURE", "ROLE", role, nombre);
    }

    @Quand("l'administration publie un circuit dont l'étape attend {int} signatures")
    public void publieUnNombre(int nombre) throws Exception {
        publierLeCircuit(typeDePlan.toString(), "COSIGNATURE", "ROLE", "PILOTAGE", nombre);
    }

    @Quand("l'administration publie un circuit confié au groupe {string}")
    public void publieUnGroupe(String groupe) throws Exception {
        publierLeCircuit(typeDePlan.toString(), "COSIGNATURE", groupe, "PILOTAGE", 1);
    }

    @Quand("l'administration publie un circuit pour un type de plan inconnu")
    public void publieUneDeclinaisonInconnue() throws Exception {
        publierLeCircuit(UUID.randomUUID().toString(), "COSIGNATURE", "ROLE", "PILOTAGE", 1);
    }

    @Quand("{string} publie un circuit pour le type de plan du plan")
    public void intervenantePublieUnCircuit(String qui) throws Exception {
        executer(comme(post("/api/signatures/regles"), ici, qui, "ROLE_TS_INTERVENANT")
                .content(circuit("version-de-plan", typeDePlan.toString(), "COSIGNATURE", "ROLE", "PILOTAGE", 1)));
    }

    @Quand("l'administration publie un circuit pour le type de document {string}")
    public void publieUnCircuitPourUnType(String type) throws Exception {
        executer(comme(post("/api/signatures/regles"), ici, "admin.bdd", "ROLE_TS_ADMINISTRATION")
                .content(circuit(type, null, "COSIGNATURE", "ROLE", "PILOTAGE", 1)));
    }

    @Quand("{string} du pilotage cosigne le plan")
    public void pilotageNommeCosigne(String qui) throws Exception {
        executer(comme(post(document("version-de-plan", versionDuPlan()) + "/cosignature"), ici, qui,
                "ROLE_TS_PILOTAGE"));
    }

    @Etantdonné("{string} du pilotage a cosigné le plan")
    public void pilotageNommeACosigne(String qui) throws Exception {
        pilotageNommeCosigne(qui);
        statut(200);
    }

    @Alors("la case du type de plan du plan a un circuit en vigueur de {int} étape")
    public void caseDuTypeDePlan(int etapes) throws Exception {
        for (JsonNode type : corps().get("types")) {
            for (JsonNode declinaison : type.get("declinaisons")) {
                if (declinaison.get("code").asString().equals(typeDePlan.toString())) {
                    assertThat(declinaison.get("enVigueur").get("etapes")).hasSize(etapes);
                    return;
                }
            }
        }
        throw new AssertionError("Case absente : " + typeDePlan);
    }

    @Alors("l'étape {int} du circuit a reçu {int} signature sur {int}, à l'état {string}")
    public void etapeDuCircuit(int rang, int obtenues, int requises, String etat) throws Exception {
        JsonNode etape = corps().get("circuit").get("etapes").get(rang - 1);
        assertThat(etape.get("obtenues").asInt()).isEqualTo(obtenues);
        assertThat(etape.get("signaturesRequises").asInt()).isEqualTo(requises);
        assertThat(etape.get("etat").asString()).isEqualTo(etat);
    }

    @Alors("la réponse est {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).as(contenu()).isEqualTo(attendu);
    }

    @Alors("l'état lu est {string} avec l'action {string}")
    public void etatEtAction(String etat, String action) throws Exception {
        etat(etat);
        assertThat(corps().get("actions").get(0).asString()).isEqualTo(action);
    }

    @Alors("l'état lu est {string}")
    public void etat(String etat) throws Exception {
        assertThat(corps().get("etat").asString()).isEqualTo(etat);
    }

    @Alors("l'empreinte lue compte {int} caractères")
    public void empreinte(int longueur) throws Exception {
        assertThat(corps().get("empreinte").asString()).hasSize(longueur);
    }

    @Alors("la vérification dit le contenu intact avec {int} sceau {string} valide")
    public void verification(int nombre, String fournisseur) throws Exception {
        JsonNode lue = corps();
        assertThat(lue.get("contenuIntegre").asBoolean()).isTrue();
        assertThat(lue.get("empreinteRecalculee").asString()).isEqualTo(lue.get("empreinteSignee").asString());
        assertThat(lue.get("sceaux")).hasSize(nombre).allSatisfy(sceau -> {
            assertThat(sceau.get("fournisseur").asString()).isEqualTo(fournisseur);
            assertThat(sceau.get("valide").asBoolean()).isTrue();
        });
    }

    @Alors("le journal compte l'acte {string} pour l'usager")
    public void journal(String acte) {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and usager_id = ? and reussi", Long.class, ici.code(), acte, usager)).isOne();
    }

    @Alors("la file montre le plan à l'étape {string}")
    public void file(String etape) throws Exception {
        JsonNode premier = corps().get(0);
        assertThat(premier.get("document").asString()).isEqualTo(versionDuPlan());
        assertThat(premier.get("etape").asString()).isEqualTo(etape);
    }

    @Alors("les règles lues comptent {int} types et le rôle {string}")
    public void regles(int types, String role) throws Exception {
        assertThat(corps().get("types")).hasSize(types);
        assertThat(corps().get("roles").findValuesAsString("code")).contains(role);
    }

    @Alors("la règle en vigueur pour {string} est la version {int}")
    public void enVigueur(String type, int version) throws Exception {
        for (JsonNode lu : corps().get("types")) {
            if (lu.get("code").asString().equals(type)) {
                assertThat(lu.get("enVigueur").get("version").asInt()).isEqualTo(version);
                return;
            }
        }
        throw new AssertionError("Type absent : " + type);
    }

    private void publier(String type, String motif, String cosignataire, String approbateur) throws Exception {
        executer(comme(post("/api/signatures/regles"), ici, "admin.bdd", "ROLE_TS_ADMINISTRATION")
                .content(regle(type, motif, cosignataire, approbateur)));
    }

    private static String regle(String type, String motif, String cosignataire, String approbateur)
            throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("type", type);
        corps.put("enVigueurLe", LocalDate.now(ZoneId.of("America/Toronto")).toString());
        corps.put("signatureRequise", true);
        corps.put("roleCosignataire", cosignataire);
        corps.put("roleApprobateur", approbateur);
        corps.put("motif", motif);
        return JSON.writeValueAsString(corps);
    }

    private void publierLeCircuit(String declinaison, String nature, String groupe, String code, int nombre)
            throws Exception {
        executer(comme(post("/api/signatures/regles"), ici, "admin.bdd", "ROLE_TS_ADMINISTRATION")
                .content(circuit("version-de-plan", declinaison, nature, groupe, code, nombre)));
    }

    /** Une version de la matrice (ADR-0173) : une case, et un circuit d'une étape. */
    private static String circuit(String type, String declinaison, String nature, String groupe, String code,
                                  int nombre) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("type", type);
        corps.put("declinaison", declinaison);
        corps.put("enVigueurLe", LocalDate.now(ZoneId.of("America/Toronto")).toString());
        corps.put("signatureRequise", true);
        corps.put("etapes", java.util.List.of(Map.of("nature", nature, "groupe", groupe, "code", code,
                "signaturesRequises", nombre)));
        corps.put("motif", "Matrice de l'établissement");
        return JSON.writeValueAsString(corps);
    }

    private static String refus(String motif) throws Exception {
        return JSON.writeValueAsString(Map.of("etape", "COSIGNATURE", "motif", motif));
    }

    /** Un NAM valide (chiffre de contrôle compris), tiré au hasard pour ne heurter aucun autre essai. */
    private static String nam() {
        String debut = "GAGP%02d%02d%02d".formatted(java.util.concurrent.ThreadLocalRandom.current().nextInt(50, 100),
                java.util.concurrent.ThreadLocalRandom.current().nextInt(1, 13),
                java.util.concurrent.ThreadLocalRandom.current().nextInt(1, 29));
        return java.util.stream.IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie::estValide).findFirst()
                .orElseThrow();
    }

    private String versionDuPlan() {
        return plan + "-v1";
    }

    private String document(String type, String identifiant) {
        return "/api/signatures/usagers/" + usager + "/documents/" + type + "/" + identifiant;
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    private String contenu() {
        try {
            return reponse.getContentAsString(StandardCharsets.UTF_8);
        } catch (java.io.UnsupportedEncodingException illisible) {
            return "";
        }
    }

    private static MockHttpServletRequestBuilder pilotage(MockHttpServletRequestBuilder requete,
                                                          IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, "chef.bdd", "ROLE_TS_PILOTAGE");
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }
}
