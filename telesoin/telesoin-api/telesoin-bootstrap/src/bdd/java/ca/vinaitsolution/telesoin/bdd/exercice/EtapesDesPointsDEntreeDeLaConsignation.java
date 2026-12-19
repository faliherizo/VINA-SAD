package ca.vinaitsolution.telesoin.bdd.exercice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée de la consignation par champ d'exercice » (US-421, lot D2, CE-01 à CE-34; lot
 * D3, CE-35 à CE-44) et de « Volets du dossier de santé sous les règles de consignation » (US-452, CE-45 à
 * CE-51),
 * dans l'application démarrée sur PostgreSQL : l'identité passe par les en-têtes du profil
 * {@code test-postgres}. Les comptes portent le code de l'établissement : l'identifiant d'un compte est
 * unique sur toute la plateforme.
 */
public class EtapesDesPointsDEntreeDeLaConsignation {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String INTERVENANT = "ROLE_TS_INTERVENANT";
    private static final String FORMULAIRE = "EVAL-D2";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final DepotUsagers usagers;
    private final DepotEpisodesSuivi episodes;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private String infirmiere;
    private String travailleuseSociale;
    private UUID usager;
    private String note;
    private String fiche;
    private String nouvelleFiche;
    private String probleme;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDeLaConsignation(MockMvc mvc, JdbcTemplate jdbc, DepotUsagers usagers,
                                                  DepotEpisodesSuivi episodes, CatalogueDesModules catalogue,
                                                  DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.usagers = usagers;
        this.episodes = episodes;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf avec une infirmière et une travailleuse sociale de leur champ d'exercice")
    public void etablissement() throws Exception {
        ici = etablissements.nouveau();
        infirmiere = compte("inf");
        travailleuseSociale = compte("ts");
        executer(admin(post(champ(infirmiere, profession("INFIRMIERE")))));
        statut(200);
        executer(admin(post(champ(travailleuseSociale, profession("TRAVAILLEUR_SOCIAL")))));
        statut(200);
    }

    private String compte(String prefixe) {
        String identifiant = prefixe + "-" + ici.code().toLowerCase();
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                + "empreinte_mot_de_passe, creee_a) values (?, ?, ?, ?, 'empreinte', ?)", identifiant, identifiant,
                ici.code(), identifiant, Timestamp.from(Instant.now()));
        return identifiant;
    }

    @Quand("l'administration réserve le type {string} au champ {string}, motif facultatif")
    public void reserverFacultatif(String type, String champ) throws Exception {
        executer(admin(put(regle("TYPE_DE_NOTE", type(type))))
                .content(regleDe(List.of(profession(champ)), false)));
    }

    @Etantdonné("le type {string} réservé au champ {string}")
    public void typeReserve(String type, String champ) throws Exception {
        executer(admin(put(regle("TYPE_DE_NOTE", type(type)))).content(regleDe(List.of(profession(champ)), true)));
        statut(200);
    }

    @Etantdonné("le motif rendu facultatif pour le type {string}")
    public void motifFacultatif(String type) throws Exception {
        executer(admin(put(regle("TYPE_DE_NOTE", type(type)))).content(regleDe(List.of(), false)));
        statut(200);
    }

    @Etantdonné("le formulaire {string} réservé au champ {string}")
    public void formulaireReserve(String code, String champ) throws Exception {
        executer(admin(put(regle("FICHE_DE_FORMULAIRE", code))).content(regleDe(List.of(profession(champ)), true)));
        statut(200);
    }

    @Quand("l'administration définit une règle de nature {string}")
    public void natureInconnue(String nature) throws Exception {
        executer(admin(put(regle(nature, "X"))).content(regleDe(List.of(), true)));
    }

    @Quand("l'infirmière définit une règle pour le type {string}")
    public void infirmiereDefinit(String type) throws Exception {
        executer(comme(put(regle("TYPE_DE_NOTE", type(type))), infirmiere, INTERVENANT).content(regleDe(List.of(), true)));
    }

    @Quand("l'administration réserve le type {string} à un champ inconnu")
    public void champInconnu(String type) throws Exception {
        executer(admin(put(regle("TYPE_DE_NOTE", type(type)))).content(regleDe(List.of(UUID.randomUUID().toString()),
                true)));
    }

    @Quand("l'administration lit les règles de consignation")
    public void adminLitLesRegles() throws Exception {
        executer(admin(get("/api/consignation/regles")));
    }

    @Quand("l'infirmière lit les règles de consignation")
    public void infirmiereLitLesRegles() throws Exception {
        executer(comme(get("/api/consignation/regles"), infirmiere, INTERVENANT));
    }

    @Alors("la règle relue nomme le champ {string}")
    public void regleNommeLeChamp(String code) throws Exception {
        assertThat(corps().get("champs").get(0).get("code").asString()).isEqualTo(code);
        assertThat(corps().get("motifDeCorrectionExige").asBoolean()).isFalse();
    }

    @Alors("une règle de nature {string} y figure")
    public void regleFigure(String nature) throws Exception {
        assertThat(corps().findValuesAsString("nature")).contains(nature);
    }

    @Quand("l'administration attribue le champ {string} à la travailleuse sociale")
    public void attribuer(String champ) throws Exception {
        executer(admin(post(champ(travailleuseSociale, profession(champ)))));
    }

    @Quand("l'administration attribue un champ mal formé à la travailleuse sociale")
    public void champMalForme() throws Exception {
        executer(admin(post(champ(travailleuseSociale, "pas-un-uuid"))));
    }

    @Quand("l'infirmière attribue le champ {string} à la travailleuse sociale")
    public void infirmiereAttribue(String champ) throws Exception {
        executer(comme(post(champ(travailleuseSociale, profession(champ))), infirmiere, INTERVENANT));
    }

    @Quand("l'administration attribue le champ {string} à un compte inconnu")
    public void attribuerInconnu(String champ) throws Exception {
        executer(admin(post(champ("inconnu-" + UUID.randomUUID(), profession(champ)))));
    }

    @Quand("l'administration retire le champ {string} à l'infirmière")
    public void retirer(String champ) throws Exception {
        executer(admin(post(champ(infirmiere, profession(champ)) + "/retrait")));
    }

    @Quand("l'infirmière retire le champ {string} à l'infirmière")
    public void infirmiereRetire(String champ) throws Exception {
        executer(comme(post(champ(infirmiere, profession(champ)) + "/retrait"), infirmiere, INTERVENANT));
    }

    @Quand("l'administration retire le champ {string} à un compte inconnu")
    public void retirerInconnu(String champ) throws Exception {
        executer(admin(post(champ("inconnu-" + UUID.randomUUID(), profession(champ)) + "/retrait")));
    }

    @Quand("l'administration lit les champs de l'infirmière")
    public void lireLesChamps() throws Exception {
        executer(admin(get("/api/consignation/comptes/" + infirmiere + "/champs")));
    }

    @Quand("l'infirmière lit les champs de l'infirmière")
    public void infirmiereLitLesChamps() throws Exception {
        executer(comme(get("/api/consignation/comptes/" + infirmiere + "/champs"), infirmiere, INTERVENANT));
    }

    @Quand("l'administration lit les champs d'un compte inconnu")
    public void lireInconnu() throws Exception {
        executer(admin(get("/api/consignation/comptes/inconnu-" + UUID.randomUUID() + "/champs")));
    }

    @Alors("le compte détient les champs {string}")
    public void detient(String codes) throws Exception {
        assertThat(corps().get("champs").findValuesAsString("code")).containsExactlyInAnyOrder(codes.split(","));
    }

    @Alors("le compte ne détient aucun champ")
    public void aucunChamp() throws Exception {
        assertThat(corps().get("champs")).isEmpty();
        assertThat(corps().get("mouvements")).hasSize(2);
    }

    @Quand("la travailleuse sociale demande ses types de note permis")
    public void typesPermis() throws Exception {
        executer(comme(get("/api/interventions/types-permis"), travailleuseSociale, INTERVENANT));
    }

    @Quand("un usager demande ses types de note permis")
    public void typesPermisParUnUsager() throws Exception {
        executer(comme(get("/api/interventions/types-permis"), UUID.randomUUID().toString(), "ROLE_TS_USAGER"));
    }

    @Alors("le type {string} est proposé, non le type {string}")
    public void typesProposes(String propose, String absent) throws Exception {
        assertThat(corps().findValuesAsString("code")).contains(propose).doesNotContain(absent);
    }

    @Etantdonné("un usager suivi dans l'établissement")
    public void usagerSuivi() {
        if (usager != null) {
            return;
        }
        IdentifiantUsager identifiant = new IdentifiantUsager(UUID.randomUUID());
        usagers.enregistrer(Usager.reconstituer(identifiant, ici, new Usager.Identite(
                new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jean", LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, Instant.now(), "adm", Instant.now()));
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(identifiant, ici, "MPOC-STD", 1, null),
                Instant.now().minus(Duration.ofDays(10)), "pilote.bdd"));
        usager = identifiant.valeur();
    }

    @Quand("l'infirmière consigne une note de type {string}")
    public void infirmiereConsigne(String type) throws Exception {
        consigner(infirmiere, type, null);
    }

    @Quand("la travailleuse sociale consigne une note de type {string}")
    public void travailleuseConsigne(String type) throws Exception {
        consigner(travailleuseSociale, type, null);
    }

    @Etantdonné("une note de type {string} consignée par l'infirmière")
    public void noteConsignee(String type) throws Exception {
        consigner(infirmiere, type, null);
        statut(201);
        note = corps().get("identifiant").asString();
    }

    @Etantdonné("une note de type {string} réalisée il y a {int} jours, consignée par l'infirmière")
    public void noteTardive(String type, int jours) throws Exception {
        consigner(infirmiere, type, Instant.now().minus(Duration.ofDays(jours)));
        statut(201);
        note = corps().get("identifiant").asString();
    }

    private void consigner(String qui, String type, Instant realiseeA) throws Exception {
        Map<String, Object> demande = new HashMap<>(Map.of("type", type(type), "resume", "Suivi à domicile.",
                "dureeMinutes", 20));
        if (realiseeA != null) {
            demande.put("realiseeA", realiseeA.toString());
        }
        executer(comme(post("/api/interventions/usagers/" + usager), qui, INTERVENANT)
                .content(JSON.writeValueAsString(demande)));
    }

    @Quand("l'infirmière ajoute l'addenda {string}")
    public void addenda(String texte) throws Exception {
        executer(comme(post("/api/interventions/" + note + "/addenda"), infirmiere, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("texte", texte))));
    }

    @Quand("un usager ajoute un addenda à la note")
    public void addendaParUnUsager() throws Exception {
        executer(comme(post("/api/interventions/" + note + "/addenda"), usager.toString(), "ROLE_TS_USAGER")
                .content(JSON.writeValueAsString(Map.of("texte", "Précision"))));
    }

    @Quand("l'infirmière ajoute un addenda à une note inconnue")
    public void addendaInconnu() throws Exception {
        executer(comme(post("/api/interventions/" + UUID.randomUUID() + "/addenda"), infirmiere, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("texte", "Précision"))));
    }

    @Alors("la note relue porte l'addenda {string}, sans être rectifiée")
    public void noteAvecAddenda(String texte) throws Exception {
        executer(comme(get("/api/interventions/usagers/" + usager), infirmiere, INTERVENANT));
        statut(200);
        JsonNode lue = noteLue();
        assertThat(lue.get("addenda").get(0).get("texte").asString()).isEqualTo(texte);
        assertThat(lue.get("addenda").get(0).get("auteur").asString()).isEqualTo(infirmiere);
        // Une valeur nulle est omise de la réponse : la note n'en rectifie aucune.
        assertThat(lue.hasNonNull("noteRectifiee")).isFalse();
    }

    @Quand("l'infirmière rectifie la note sans motif")
    public void rectifierSansMotif() throws Exception {
        executer(comme(post("/api/interventions/" + note + "/rectification"), infirmiere, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("resume", "Suivi à domicile : plaie propre."))));
    }

    @Quand("l'infirmière lit les notes de l'usager")
    public void lireLesNotes() throws Exception {
        executer(comme(get("/api/interventions/usagers/" + usager), infirmiere, INTERVENANT));
    }

    @Alors("la note lue est tardive, motif de correction exigé")
    public void noteTardiveLue() throws Exception {
        JsonNode lue = noteLue();
        assertThat(lue.get("tardive").asBoolean()).isTrue();
        assertThat(lue.get("delaiDeConsignationMinutes").asLong()).isGreaterThanOrEqualTo(3 * 24 * 60L - 1);
        assertThat(lue.get("motifDeCorrectionExige").asBoolean()).isTrue();
    }

    private JsonNode noteLue() throws Exception {
        for (JsonNode element : corps().get("elements")) {
            if (element.get("identifiant").asString().equals(note)) {
                return element;
            }
        }
        throw new AssertionError("note introuvable dans la page lue");
    }

    @Etantdonné("le formulaire {string} publié pour l'intervenant")
    public void formulairePublie(String code) throws Exception {
        String pilote = "ROLE_TS_PILOTAGE";
        executer(comme(post("/api/questionnaires"), "pilote.bdd", pilote)
                .content("{\"code\":\"" + code + "\",\"titre\":\"Évaluation D2\"}"));
        statut(201);
        executer(comme(post("/api/questionnaires/" + code + "/champs-referentiel"), "pilote.bdd", pilote).content("""
                {"codeQuestion":"MODALITE","libelle":"Modalité du contact",
                 "typeDeReferentiel":"type-d-intervention","obligatoire":true}"""));
        statut(201);
        executer(comme(put("/api/questionnaires/" + code + "/destination"), "pilote.bdd", pilote)
                .content("{\"destination\":\"INTERVENANT\"}"));
        statut(204);
        executer(comme(post("/api/questionnaires/" + code + "/publication"), "pilote.bdd", pilote));
        statut(201);
    }

    @Etantdonné("une fiche du formulaire {string} remplie par l'infirmière")
    public void ficheRemplie(String code) throws Exception {
        formulairePublie(code);
        usagerSuivi();
        executer(comme(post("/api/formulaires/" + code + "/usagers/" + usager), infirmiere, INTERVENANT)
                .content("{\"reponses\":{\"MODALITE\":\"ENSEIGNEMENT\"}}"));
        statut(201);
        fiche = corps().get("identifiant").asString();
    }

    @Quand("l'infirmière corrige la fiche avec le motif {string}")
    public void corriger(String motif) throws Exception {
        corrigerPar(infirmiere, fiche, motif);
        if (reponse.getStatus() == 201) {
            nouvelleFiche = corps().get("identifiant").asString();
        }
    }

    @Quand("la travailleuse sociale corrige la fiche avec le motif {string}")
    public void travailleuseCorrige(String motif) throws Exception {
        corrigerPar(travailleuseSociale, fiche, motif);
    }

    @Quand("l'infirmière corrige la fiche sans motif")
    public void corrigerSansMotif() throws Exception {
        corrigerPar(infirmiere, fiche, null);
    }

    @Quand("l'infirmière corrige une fiche inconnue")
    public void corrigerInconnue() throws Exception {
        corrigerPar(infirmiere, UUID.randomUUID().toString(), "Erreur");
    }

    @Quand("l'infirmière envoie une correction sans réponses")
    public void correctionSansReponses() throws Exception {
        executer(comme(post(correction(fiche)), infirmiere, INTERVENANT).content("{\"motif\":\"Erreur\"}"));
    }

    private void corrigerPar(String qui, String visee, String motif) throws Exception {
        Map<String, Object> demande = new HashMap<>(Map.of("reponses", Map.of("MODALITE", "APPEL_TELEPHONIQUE")));
        if (motif != null) {
            demande.put("motif", motif);
        }
        executer(comme(post(correction(visee)), qui, INTERVENANT).content(JSON.writeValueAsString(demande)));
    }

    private String correction(String visee) {
        return "/api/formulaires/usagers/" + usager + "/fiches/" + visee + "/correction";
    }

    @Etantdonné("la version {int} du formulaire {string} retirée par le pilotage")
    public void versionRetiree(int numero, String code) throws Exception {
        executer(comme(post("/api/questionnaires/" + code + "/versions/" + numero + "/retrait"), "pilote.bdd",
                "ROLE_TS_PILOTAGE").content("{\"motif\":\"Grille remplacée\"}"));
        statut(201);
    }

    @Quand("l'infirmière demande la version de la fiche")
    public void versionDeLaFiche() throws Exception {
        executer(comme(get(version(fiche)), infirmiere, INTERVENANT));
    }

    @Quand("la travailleuse sociale demande la version de la fiche")
    public void versionParLaTravailleuseSociale() throws Exception {
        executer(comme(get(version(fiche)), travailleuseSociale, INTERVENANT));
    }

    @Quand("un usager demande la version de la fiche")
    public void versionParUnUsager() throws Exception {
        executer(comme(get(version(fiche)), UUID.randomUUID().toString(), "ROLE_TS_USAGER"));
    }

    @Quand("l'infirmière demande la version d'une fiche inconnue")
    public void versionInconnue() throws Exception {
        executer(comme(get(version(UUID.randomUUID().toString())), infirmiere, INTERVENANT));
    }

    @Quand("l'infirmière demande la version d'une fiche illisible")
    public void versionIllisible() throws Exception {
        executer(comme(get(version("pas-un-identifiant")), infirmiere, INTERVENANT));
    }

    private String version(String visee) {
        return "/api/formulaires/usagers/" + usager + "/fiches/" + visee + "/version";
    }

    @Alors("la version lue est la version {int} du formulaire {string}, avec la question {string}")
    public void versionLue(int numero, String code, String question) throws Exception {
        JsonNode lue = corps();
        assertThat(lue.get("code").asString()).isEqualTo(code);
        assertThat(lue.get("numeroVersion").asInt()).isEqualTo(numero);
        assertThat(lue.get("questions").findValuesAsString("code")).contains(question);
        executer(comme(get("/api/formulaires"), infirmiere, INTERVENANT));
        assertThat(corps().findValuesAsString("code")).as("la version retirée n'est plus offerte").doesNotContain(code);
    }

    @Alors("la fiche d'origine est corrigée par la nouvelle, qui porte le motif {string}")
    public void ficheCorrigee(String motif) throws Exception {
        executer(comme(get("/api/formulaires/usagers/" + usager + "/fiches"), infirmiere, INTERVENANT));
        statut(200);
        Map<String, JsonNode> parIdentifiant = new HashMap<>();
        corps().forEach(vue -> parIdentifiant.put(vue.get("identifiant").asString(), vue));
        assertThat(parIdentifiant.get(fiche).get("corrigeePar").asString()).isEqualTo(nouvelleFiche);
        assertThat(parIdentifiant.get(fiche).get("reponses").get("MODALITE").asString()).isEqualTo("ENSEIGNEMENT");
        assertThat(parIdentifiant.get(nouvelleFiche).get("ficheCorrigee").asString()).isEqualTo(fiche);
        assertThat(parIdentifiant.get(nouvelleFiche).get("motifCorrection").asString()).isEqualTo(motif);
    }

    @Quand("la travailleuse sociale demande les formulaires offerts")
    public void formulairesDeLaTravailleuse() throws Exception {
        executer(comme(get("/api/formulaires"), travailleuseSociale, INTERVENANT));
    }

    @Quand("l'infirmière demande les formulaires offerts")
    public void formulairesDeLInfirmiere() throws Exception {
        executer(comme(get("/api/formulaires"), infirmiere, INTERVENANT));
        statut(200);
    }

    @Alors("le formulaire {string} n'est pas offert")
    public void nonOffert(String code) throws Exception {
        assertThat(corps().findValuesAsString("code")).doesNotContain(code);
    }

    @Alors("le formulaire {string} est offert")
    public void offert(String code) throws Exception {
        assertThat(corps().findValuesAsString("code")).contains(code);
    }

    @Quand("la travailleuse sociale remplit le formulaire {string}")
    public void travailleuseRemplit(String code) throws Exception {
        executer(comme(post("/api/formulaires/" + code + "/usagers/" + usager), travailleuseSociale, INTERVENANT)
                .content("{\"reponses\":{\"MODALITE\":\"ENSEIGNEMENT\"}}"));
    }

    // Lot D3 (Devis 4.1 et 4.9, ADR-0056) : plans et mesures sous les règles, catalogue, ciblage des types de plan.

    @Quand("l'administration lit les références consignables")
    public void adminLitLesReferences() throws Exception {
        executer(admin(get("/api/consignation/references")));
    }

    @Quand("l'infirmière lit les références consignables")
    public void infirmiereLitLesReferences() throws Exception {
        executer(comme(get("/api/consignation/references"), infirmiere, INTERVENANT));
    }

    @Alors("les références couvrent les natures {string}")
    public void referencesCouvrent(String natures) throws Exception {
        assertThat(corps().findValuesAsString("nature")).contains(natures.split(","));
        assertThat(corps().findValuesAsString("reference")).contains("GLYCEMIE");
    }

    @Quand("l'administration réserve le formulaire {string} au champ {string}")
    public void reserverUnFormulaire(String code, String champ) throws Exception {
        executer(admin(put(regle("FICHE_DE_FORMULAIRE", code))).content(regleDe(List.of(profession(champ)), true)));
    }

    @Alors("le refus dit {string}")
    public void refusDit(String texte) throws Exception {
        assertThat(corps().get("detail").asString()).contains(texte);
    }

    @Etantdonné("le type de plan {string} réservé au champ {string}")
    public void typeDePlanReserve(String type, String champ) throws Exception {
        executer(admin(put(regle("TYPE_DE_PLAN", typeDePlan(type)))).content(regleDe(List.of(profession(champ)),
                true)));
        statut(200);
    }

    @Etantdonné("le paramètre {string} réservé au champ {string}")
    public void parametreReserve(String parametre, String champ) throws Exception {
        executer(admin(put(regle("PARAMETRE_DE_MESURE", parametre))).content(regleDe(List.of(profession(champ)),
                true)));
        statut(200);
    }

    @Quand("la travailleuse sociale ouvre un plan de type {string}")
    public void travailleuseOuvre(String type) throws Exception {
        ouvrirUnPlan(travailleuseSociale, type);
    }

    @Quand("l'infirmière ouvre un plan de type {string}")
    public void infirmiereOuvre(String type) throws Exception {
        ouvrirUnPlan(infirmiere, type);
    }

    private void ouvrirUnPlan(String qui, String type) throws Exception {
        executer(comme(post("/api/plans-d-intervention/usagers/" + usager), qui, INTERVENANT).content(
                JSON.writeValueAsString(Map.of("type", typeDePlan(type), "titre", "Plan de M. Lavoie", "contenu",
                        Map.of("enVigueurLe", LocalDate.now().toString(), "elements", List.of(Map.of(
                                "problematique", "Risque de chute", "objectif", "Aucune chute",
                                "moyens", "Barres d'appui", "etat", "ACTIF")))))));
    }

    @Quand("la travailleuse sociale demande les types de plan proposés")
    public void typesDePlanProposes() throws Exception {
        executer(comme(get("/api/plans-d-intervention/usagers/" + usager + "/types-proposes"), travailleuseSociale,
                INTERVENANT));
    }

    @Quand("un usager demande les types de plan proposés")
    public void typesDePlanProposesParUnUsager() throws Exception {
        executer(comme(get("/api/plans-d-intervention/usagers/" + usager + "/types-proposes"), usager.toString(),
                "ROLE_TS_USAGER"));
    }

    @Alors("le type de plan {string} n'est pas proposé, pour le motif {string}")
    public void typeDePlanNonPropose(String type, String motif) throws Exception {
        String identifiant = typeDePlan(type);
        JsonNode trouve = null;
        for (JsonNode propose : corps()) {
            if (propose.get("type").get("identifiant").asString().equals(identifiant)) {
                trouve = propose;
            }
        }
        assertThat(trouve).as("type %s parmi les types examinés", type).isNotNull();
        assertThat(trouve.get("propose").asBoolean()).isFalse();
        assertThat(trouve.get("motifs").get(0).asString()).isEqualTo(motif);
    }

    @Quand("la travailleuse sociale saisit une glycémie pour l'usager")
    public void travailleuseSaisit() throws Exception {
        saisirUneGlycemie(travailleuseSociale);
    }

    @Quand("l'infirmière saisit une glycémie pour l'usager")
    public void infirmiereSaisit() throws Exception {
        saisirUneGlycemie(infirmiere);
    }

    private void saisirUneGlycemie(String qui) throws Exception {
        executer(comme(post("/api/espace-usager/" + usager + "/mesures"), qui, INTERVENANT)
                .content("{\"parametre\":\"GLYCEMIE\",\"valeur\":6.2}"));
    }

    @Quand("le pilotage cible le type de plan {string} sur la profession {string}")
    public void piloteCible(String type, String profession) throws Exception {
        cibler(pilote(put("/api/plans-d-intervention/ciblages/" + typeDePlan(type))), profession);
    }

    @Quand("l'infirmière cible le type de plan {string} sur la profession {string}")
    public void infirmiereCible(String type, String profession) throws Exception {
        cibler(comme(put("/api/plans-d-intervention/ciblages/" + typeDePlan(type)), infirmiere, INTERVENANT),
                profession);
    }

    private void cibler(MockHttpServletRequestBuilder requete, String profession) throws Exception {
        executer(requete.content(JSON.writeValueAsString(Map.of("professions", List.of(profession)))));
    }

    @Quand("le pilotage lit les ciblages des types de plan")
    public void piloteLitLesCiblages() throws Exception {
        executer(pilote(get("/api/plans-d-intervention/ciblages")));
    }

    @Quand("l'infirmière lit les ciblages des types de plan")
    public void infirmiereLitLesCiblages() throws Exception {
        executer(comme(get("/api/plans-d-intervention/ciblages"), infirmiere, INTERVENANT));
    }

    @Alors("le ciblage du type de plan {string} nomme la profession {string}")
    public void ciblageNomme(String type, String profession) throws Exception {
        String identifiant = typeDePlan(type);
        JsonNode trouve = null;
        for (JsonNode ciblage : corps().get("types")) {
            if (ciblage.get("type").asString().equals(identifiant)) {
                trouve = ciblage;
            }
        }
        assertThat(trouve).as("ciblage du type %s", type).isNotNull();
        assertThat(trouve.get("dimensions").get("professions").get(0).asString()).isEqualTo(profession);
        assertThat(trouve.get("definiPar").asString()).isEqualTo("pilote-" + ici.code().toLowerCase());
    }

    // US-452 (Devis 4.1) : les volets du dossier de santé sous les règles de consignation.

    @Etantdonné("le volet {string} réservé au champ {string}")
    public void voletReserve(String nature, String champ) throws Exception {
        executer(admin(put(regle(nature, "volet"))).content(regleDe(List.of(profession(champ)), true)));
        statut(200);
    }

    @Quand("l'administration règle le volet {string} avec la référence {string}")
    public void reglerLeVolet(String nature, String reference) throws Exception {
        executer(admin(put(regle(nature, reference))).content(regleDe(List.of(profession("INFIRMIERE")), true)));
    }

    @Quand("la travailleuse sociale demande ses volets permis")
    public void voletsDeLaTravailleuse() throws Exception {
        executer(comme(get("/api/sante/volets-permis"), travailleuseSociale, INTERVENANT));
    }

    @Quand("l'infirmière demande ses volets permis")
    public void voletsDeLInfirmiere() throws Exception {
        executer(comme(get("/api/sante/volets-permis"), infirmiere, INTERVENANT));
    }

    @Alors("les volets permis sont {string}")
    public void voletsPermis(String volets) throws Exception {
        List<String> permis = new ArrayList<>();
        for (String volet : List.of("problemes", "allergies", "medication", "consultations")) {
            if (corps().get(volet).asBoolean()) {
                permis.add(volet);
            }
        }
        assertThat(permis).containsExactly(volets.split(","));
    }

    @Quand("la travailleuse sociale consigne un problème de santé à l'usager")
    public void travailleuseConsigneUnProbleme() throws Exception {
        consignerUnProbleme(travailleuseSociale);
    }

    @Quand("l'infirmière consigne un problème de santé à l'usager")
    public void infirmiereConsigneUnProbleme() throws Exception {
        consignerUnProbleme(infirmiere);
    }

    @Etantdonné("un problème de santé consigné par l'infirmière à l'usager")
    public void problemeConsigne() throws Exception {
        consignerUnProbleme(infirmiere);
        statut(201);
        probleme = corps().get("identifiant").asString();
    }

    private void consignerUnProbleme(String qui) throws Exception {
        executer(comme(post(sante("/problemes")), qui, INTERVENANT).content(JSON.writeValueAsString(Map.of(
                "libelle", "Insuffisance cardiaque", "constateA", Instant.now().minus(Duration.ofDays(1)).toString()))));
    }

    @Quand("la travailleuse sociale résout ce problème de santé")
    public void travailleuseResout() throws Exception {
        executer(comme(post(sante("/problemes/" + probleme + "/resolution")), travailleuseSociale, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("resoluA", Instant.now().toString()))));
    }

    @Quand("la travailleuse sociale retire ce problème de santé")
    public void travailleuseRetire() throws Exception {
        executer(comme(post(sante("/problemes/" + probleme + "/erreur")), travailleuseSociale, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("motif", "Mauvais dossier"))));
    }

    @Quand("la travailleuse sociale déclare aucune allergie connue à l'usager")
    public void aucuneAllergie() throws Exception {
        executer(comme(post(sante("/allergies/aucune-connue")), travailleuseSociale, INTERVENANT));
    }

    @Quand("la travailleuse sociale consigne un médicament à l'usager")
    public void travailleuseConsigneUnMedicament() throws Exception {
        // La règle se vérifie avant les listes : des valeurs quelconques suffisent à éprouver le refus.
        executer(comme(post(sante("/medication")), travailleuseSociale, INTERVENANT).content(JSON.writeValueAsString(
                Map.of("denomination", "Metoprolol 50 mg", "posologie", "1 comprimé par jour",
                        "voie", UUID.randomUUID().toString(), "source", UUID.randomUUID().toString(),
                        "debutA", Instant.now().minus(Duration.ofDays(1)).toString()))));
    }

    @Quand("la travailleuse sociale consigne une consultation à l'usager")
    public void travailleuseConsigneUneConsultation() throws Exception {
        executer(comme(post(sante("/consultations")), travailleuseSociale, INTERVENANT).content(
                JSON.writeValueAsString(Map.of("type", UUID.randomUUID().toString(), "motif", "Essoufflement",
                        "realiseeA", Instant.now().minus(Duration.ofHours(1)).toString()))));
    }

    private String sante(String suite) {
        return "/api/usagers/" + usager + "/sante" + suite;
    }

    private MockHttpServletRequestBuilder pilote(MockHttpServletRequestBuilder requete) {
        return comme(requete, "pilote-" + ici.code().toLowerCase(), "ROLE_TS_PILOTAGE");
    }

    private String typeDePlan(String code) throws Exception {
        return valeur("type-de-plan", code);
    }

    @Alors("la consignation répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    private String profession(String code) throws Exception {
        return valeur("profession", code);
    }

    private String type(String code) throws Exception {
        return valeur("type-d-intervention", code);
    }

    private String valeur(String referentiel, String code) throws Exception {
        MockHttpServletResponse lue = mvc.perform(admin(get("/api/referentiels/" + referentiel))).andReturn()
                .getResponse();
        List<String> trouves = new ArrayList<>();
        for (JsonNode valeur : JSON.readTree(lue.getContentAsString(StandardCharsets.UTF_8))) {
            if (valeur.get("code").asString().equals(code)) {
                trouves.add(valeur.get("id").asString());
            }
        }
        assertThat(trouves).as("valeur %s de %s", code, referentiel).hasSize(1);
        return trouves.getFirst();
    }

    private static String regle(String nature, String reference) {
        return "/api/consignation/regles/" + nature + "/" + reference;
    }

    private static String champ(String compte, String champ) {
        return "/api/consignation/comptes/" + compte + "/champs/" + champ;
    }

    private static String regleDe(List<String> champs, boolean motifExige) throws Exception {
        return JSON.writeValueAsString(Map.of("champs", champs, "motifDeCorrectionExige", motifExige));
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder requete) {
        return comme(requete, "admin-" + ici.code().toLowerCase(), "ROLE_TS_ADMINISTRATION");
    }

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String qui, String roles) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", roles).contentType(MediaType.APPLICATION_JSON);
    }
}
