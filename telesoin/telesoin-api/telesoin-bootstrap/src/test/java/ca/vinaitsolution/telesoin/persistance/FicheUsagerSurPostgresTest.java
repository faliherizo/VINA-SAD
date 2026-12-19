package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Lot B1 — critères 3.2 à 3.5 du Devis, sur la vraie base : fiche synthèse enregistrée et relue,
 * historique champ par champ en ajout seul (la base refuse la réécriture), recherche multicritère par
 * ses index, consignes de sécurité retirées sans être réécrites, et rien qui franchisse l'établissement.
 */
@AutoConfigureMockMvc
@DisplayName("Fiche usager SAD sur PostgreSQL (critères 3.2 à 3.5)")
class FicheUsagerSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotFichesUsager fiches;
    @Autowired private DepotConsignesDeSecurite consignes;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder intervenant(MockHttpServletRequestBuilder requete,
                                                            IdentifiantEtablissement etablissement) {
        return en(requete, etablissement, "ROLE_TS_INTERVENANT");
    }

    /* Un NAM valide, distinct à chaque appel : le chiffre de contrôle se cherche, il ne se recopie pas. */
    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "FICU4002%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie::estValide)
                .findFirst().orElseThrow();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        return JSON.readTree(mvc.perform(requete).andExpect(status().is2xxSuccessful()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private String valeur(IdentifiantEtablissement etablissement, String type, String code) throws Exception {
        for (JsonNode valeur : lire(intervenant(get("/api/referentiels/" + type), etablissement))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    private String inscrire(IdentifiantEtablissement etablissement, String nom, String prenom, String nam)
            throws Exception {
        return lire(en(post("/api/registre-usagers"), etablissement, "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam, "nom", nom, "prenom", prenom,
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
    }

    private Map<String, Object> fiche(IdentifiantEtablissement etablissement, int version, String numero,
                                      String identifiantSource, String municipalite) throws Exception {
        return Map.of("version", version, "numeroDeDossier", numero,
                "langue", valeur(etablissement, "langue", "FR"), "preferences", "Visites en matinée",
                "adresses", List.of(Map.of("type", valeur(etablissement, "type-d-adresse", "DOMICILE"),
                        "adresseCivique", "12, rue de la Mer", "municipalite", municipalite, "codePostal", "g4x1a1",
                        "lieuDePrestation", true, "indications", "Entrée arrière")),
                "personnesRessources", List.of(Map.of("nom", "Julie Tremblay",
                        "lien", valeur(etablissement, "lien-avec-l-usager", "ENFANT"),
                        "role", valeur(etablissement, "role-de-personne-ressource", "PERSONNE_A_JOINDRE"),
                        "telephone", "418-555-0101")),
                "identifiantsSources", List.of(Map.of("systeme", valeur(etablissement, "systeme-source", "ICLSC"),
                        "valeur", identifiantSource)));
    }

    @Test
    @DisplayName("3.2 et 3.4 — la fiche s'enregistre, se relit en une synthèse, et chaque modification entre à l'historique")
    void ficheEtHistorique() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String nam = nam();
        String louise = inscrire(ici, "Tremblay", "Louise", nam);

        mvc.perform(intervenant(put("/api/registre-usagers/{id}/fiche", louise), ici)
                        .content(JSON.writeValueAsString(fiche(ici, 0, "d-001", "ICLSC-1", "Gaspé"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.numeroDeDossier").value("D-001"))
                .andExpect(jsonPath("$.adresses[0].codePostal").value("G4X 1A1"))
                .andExpect(jsonPath("$.adresses[0].type.libelle").value("Domicile"))
                .andExpect(jsonPath("$.personnesRessources[0].role.libelle").value("Personne à joindre en cas d'urgence"))
                .andExpect(jsonPath("$.identifiantsSources[0].systeme.libelle").value("I-CLSC"));
        mvc.perform(en(put("/api/registre-usagers/{id}/fiche", louise), ici, "ROLE_TS_INSCRIPTION")
                        .content(JSON.writeValueAsString(fiche(ici, 1, "D-001", "ICLSC-1", "Percé"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        mvc.perform(intervenant(put("/api/registre-usagers/{id}/fiche", louise), ici)
                        .content(JSON.writeValueAsString(fiche(ici, 1, "D-002", "ICLSC-1", "Gaspé"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("rechargez-la")));
        inscrire(ici, "Tremblay-Côté", "Louise", nam);

        mvc.perform(en(get("/api/registre-usagers/{id}/fiche/historique", louise), ici, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].numero").value(3))
                .andExpect(jsonPath("$[0].auteur").value("essai.role_ts_inscription"))
                .andExpect(jsonPath("$[0].changements[0].libelle").value("Nom de famille"))
                .andExpect(jsonPath("$[0].changements[0].avant").value("Tremblay"))
                .andExpect(jsonPath("$[0].changements[0].apres").value("Tremblay-Côté"))
                .andExpect(jsonPath("$[1].changements[0].champ").value("adresses"))
                .andExpect(jsonPath("$[1].changements[0].avant").value(org.hamcrest.Matchers.containsString("Gaspé")))
                .andExpect(jsonPath("$[1].changements[0].apres").value(org.hamcrest.Matchers.containsString("Percé")))
                .andExpect(jsonPath("$[2].changements.length()").value(6));
        mvc.perform(en(get("/api/registre-usagers/{id}/fiche", louise), ici, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identite.nom").value("Tremblay-Côté"))
                .andExpect(jsonPath("$.adresses[0].municipalite").value("Percé"));
        mvc.perform(en(put("/api/registre-usagers/{id}/fiche", louise), ici, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(fiche(ici, 2, "D-001", "ICLSC-1", "Gaspé"))))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'MODIFIER_LA_FICHE_USAGER' and usager_id = ? and reussi = true", Long.class, ici.code(),
                UUID.fromString(louise))).as("chaque modification est journalisée, l'usager nommé").isEqualTo(2);
    }

    @Test
    @DisplayName("3.4 — l'historique de la fiche est en ajout seul : la base refuse de le réécrire ou d'en retirer")
    void historiqueEnAjoutSeul() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String usager = inscrire(ici, "Gagnon", "Paul", nam());
        mvc.perform(intervenant(put("/api/registre-usagers/{id}/fiche", usager), ici)
                .content(JSON.writeValueAsString(fiche(ici, 0, "D-9", "ICLSC-9", "Gaspé")))).andExpect(status().isOk());
        UUID id = UUID.fromString(usager);

        assertThatThrownBy(() -> jdbc.update("update fiche_usager_changement set apres = 'falsifié' where usager_id = ?",
                id)).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from fiche_usager_version where usager_id = ?", id))
                .hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("truncate fiche_usager_changement")).hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("3.2 — numéro de dossier et identifiant source ne désignent qu'un usager; une révision concurrente est refusée")
    void uniciteEtConcurrence() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String premier = inscrire(ici, "Roy", "Anne", nam());
        String second = inscrire(ici, "Roy", "Marc", nam());
        mvc.perform(intervenant(put("/api/registre-usagers/{id}/fiche", premier), ici)
                .content(JSON.writeValueAsString(fiche(ici, 0, "D-7", "ICLSC-7", "Gaspé")))).andExpect(status().isOk());

        mvc.perform(intervenant(put("/api/registre-usagers/{id}/fiche", second), ici)
                        .content(JSON.writeValueAsString(fiche(ici, 0, "D-7", "ICLSC-8", "Gaspé"))))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(intervenant(put("/api/registre-usagers/{id}/fiche", second), ici)
                        .content(JSON.writeValueAsString(fiche(ici, 0, "D-8", "ICLSC-7", "Gaspé"))))
                .andExpect(status().isUnprocessableEntity());

        IdentifiantUsager usager = new IdentifiantUsager(UUID.fromString(premier));
        ModificationDeLaFiche modification = new ModificationDeLaFiche(usager, ici, "essai", Instant.now(),
                List.of(new ChangementDeChamp(ChangementDeChamp.PREFERENCES, null, "autre")));
        assertThatThrownBy(() -> fiches.enregistrer(new FicheUsager.Revision(new FicheUsager(usager, ici, 1,
                ContenuDeLaFiche.vide()), modification))).as("deux créations concurrentes")
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> fiches.enregistrer(new FicheUsager.Revision(new FicheUsager(usager, ici, 5,
                ContenuDeLaFiche.vide()), modification))).as("une révision sur une version périmée")
                .isInstanceOf(RegleMetierViolee.class);
        ContexteAutorisation contexte = new ContexteAutorisation("essai", ici, Set.of(), Set.of());
        assertThat(fiches.deCes(contexte, List.of())).isEmpty();
        assertThat(fiches.deLUsager(contexte, usager)).map(FicheUsager::version).contains(1);
    }

    @Test
    @DisplayName("3.3 — recherche par nom, prénom, naissance, NAM, numéro de dossier, adresse et identifiant source, cloisonnée")
    void recherche() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        String namLouise = nam();
        String louise = inscrire(ici, "Tremblay", "Louise", namLouise);
        inscrire(ici, "Tremblay", "Marc_Antoine", nam());
        inscrire(voisin, "Tremblay", "Louise", nam());
        mvc.perform(intervenant(put("/api/registre-usagers/{id}/fiche", louise), ici)
                .content(JSON.writeValueAsString(fiche(ici, 0, "D-100", "ICLSC-100", "Gaspé")))).andExpect(status().isOk());

        String namEspace = namLouise.substring(0, 4) + " " + namLouise.substring(4, 8) + "-" + namLouise.substring(8);
        for (Map<String, String> criteres : List.of(Map.of("nom", "trem", "prenom", "LOU"),
                Map.of("dateDeNaissance", "1948-03-12", "prenom", "louise"), Map.of("nam", namEspace),
                Map.of("numeroDeDossier", "d-100"), Map.of("adresse", "12, rue"), Map.of("adresse", "gasp"),
                Map.of("adresse", "G4X 1"), Map.of("identifiantSource", "ICLSC-100"))) {
            MockHttpServletRequestBuilder requete = get("/api/registre-usagers/recherche");
            criteres.forEach(requete::param);
            mvc.perform(intervenant(requete, ici))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(1))
                    .andExpect(jsonPath("$.elements[0].identifiant").value(louise))
                    .andExpect(jsonPath("$.elements[0].numeroDeDossier").value("D-100"))
                    .andExpect(jsonPath("$.elements[0].adresse").value("12, rue de la Mer, Gaspé"));
        }
        mvc.perform(intervenant(get("/api/registre-usagers/recherche?nom=tremblay&taille=1&page=1"), ici))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.elements.length()").value(1))
                .andExpect(jsonPath("$.elements[0].nomAffichage").value("Tremblay, Marc_Antoine"));
        mvc.perform(intervenant(get("/api/registre-usagers/recherche?prenom=marc_"), ici))
                .andExpect(jsonPath("$.total").value(1));
        // Un joker saisi se cherche tel quel : « marc% » ne trouve personne.
        mvc.perform(intervenant(get("/api/registre-usagers/recherche").param("prenom", "marc%"), ici))
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(intervenant(get("/api/registre-usagers/recherche"), ici)).andExpect(status().isUnprocessableEntity());
        mvc.perform(en(get("/api/registre-usagers/recherche?nom=t"), ici, "ROLE_TS_PARC")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("3.3 (US-601) — la recherche ignore les accents, dans les deux sens, aux deux recherches")
    void rechercheSansAccents() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String helene = inscrire(ici, "Bélanger", "Hélène", nam());
        String noel = inscrire(ici, "Noel", "Francois", nam());
        inscrire(ici, "Tremblay", "Louise", nam());
        mvc.perform(intervenant(put("/api/registre-usagers/{id}/fiche", helene), ici)
                .content(JSON.writeValueAsString(fiche(ici, 0, "D-601", "ICLSC-601", "Gaspé")))).andExpect(status().isOk());

        for (Map<String, String> criteres : List.of(Map.of("nom", "belanger"), Map.of("nom", "BELANGER"),
                Map.of("prenom", "helene"), Map.of("nom", "bel", "prenom", "HÉL"), Map.of("adresse", "gaspe"),
                Map.of("adresse", "GASPÉ"))) {
            MockHttpServletRequestBuilder requete = get("/api/registre-usagers/recherche");
            criteres.forEach(requete::param);
            mvc.perform(intervenant(requete, ici))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(1))
                    .andExpect(jsonPath("$.elements[0].identifiant").value(helene));
        }
        // L'inverse : un terme accentué trouve un nom saisi sans accent.
        mvc.perform(intervenant(get("/api/registre-usagers/recherche").param("nom", "Noël").param("prenom", "François"), ici))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.elements[0].identifiant").value(noel));
        // La recherche rapide du registre (nom, prénom ou NAM) plie de même.
        for (String terme : List.of("belanger", "LANGER", "hélène", "noël")) {
            mvc.perform(en(get("/api/registre-usagers").param("terme", terme), ici, "ROLE_TS_INSCRIPTION"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(1));
        }
        mvc.perform(en(get("/api/registre-usagers").param("terme", "bélanger"), ici, "ROLE_TS_INSCRIPTION"))
                .andExpect(jsonPath("$.elements[0].identifiant").value(helene));
    }

    @Test
    @DisplayName("3.5 — une consigne se donne, se lit en vigueur, se retire avec motif; la base refuse toute autre réécriture")
    void consignes() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        String usager = inscrire(ici, "Lavoie", "Rose", nam());
        String aujourdHui = LocalDate.now(ZoneId.of("America/Toronto")).toString();
        String categorie = valeur(ici, "categorie-de-consigne-de-securite", "INTERVENTION_A_DEUX");

        JsonNode consigne = lire(intervenant(post("/api/registre-usagers/{id}/consignes-de-securite", usager), ici)
                .content(JSON.writeValueAsString(Map.of("categorie", categorie, "texte", "Chien non attaché",
                        "debut", aujourdHui))));
        lire(en(post("/api/registre-usagers/{id}/consignes-de-securite", usager), ici, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(Map.of("categorie", categorie, "texte", "À venir",
                        "debut", LocalDate.parse(aujourdHui).plusDays(5).toString()))));

        mvc.perform(en(get("/api/registre-usagers/{id}/consignes-de-securite", usager), ici, "ROLE_TS_INSCRIPTION"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].categorie.libelle").value("Intervention à deux"))
                .andExpect(jsonPath("$[0].enVigueur").value(true));
        mvc.perform(intervenant(post("/api/registre-usagers/{id}/consignes-de-securite/{c}/retrait", usager,
                        consigne.get("identifiant").asString()), ici).content("{\"motif\":\"Chien donné\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(intervenant(post("/api/registre-usagers/{id}/consignes-de-securite/{c}/retrait", usager,
                        consigne.get("identifiant").asString()), ici).content("{\"motif\":\"encore\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(intervenant(get("/api/registre-usagers/{id}/consignes-de-securite", usager), ici))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(intervenant(get("/api/registre-usagers/{id}/consignes-de-securite?toutes=true", usager), ici))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.retiree == true)].motifDeRetrait").value("Chien donné"));
        mvc.perform(intervenant(get("/api/registre-usagers/{id}/consignes-de-securite", usager), voisin))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(en(post("/api/registre-usagers/{id}/consignes-de-securite", usager), ici, "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("categorie", categorie, "texte", "x", "debut", aujourdHui))))
                .andExpect(status().isForbidden());

        UUID id = UUID.fromString(consigne.get("identifiant").asString());
        assertThatThrownBy(() -> jdbc.update("update consigne_securite set texte = 'réécrite' where identifiant = ?", id))
                .hasMessageContaining("se retire une fois");
        assertThatThrownBy(() -> jdbc.update("delete from consigne_securite where identifiant = ?", id))
                .hasMessageContaining("se retire une fois");
    }

    @Test
    @DisplayName("3.5 — la lecture en lot des consignes en vigueur, que l'agenda et la route consommeront")
    void lectureEnLot() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager rose = new IdentifiantUsager(UUID.fromString(inscrire(ici, "Lavoie", "Rose", nam())));
        IdentifiantUsager paul = new IdentifiantUsager(UUID.fromString(inscrire(ici, "Lavoie", "Paul", nam())));
        IdentifiantValeur categorie = new IdentifiantValeur(UUID.fromString(valeur(ici,
                "categorie-de-consigne-de-securite", "RISQUE_AU_DOMICILE")));
        LocalDate jour = LocalDate.of(2027, 2, 1);
        // PostgreSQL conserve la microseconde : l'horloge de Linux donne la nanoseconde (celle de macOS, la
        // microseconde), et la consigne relue ne serait plus égale à celle qu'on a écrite.
        Instant consigneeA = Instant.now().truncatedTo(ChronoUnit.MICROS);
        ConsigneDeSecurite escalier = new ConsigneDeSecurite(UUID.randomUUID(), rose, ici, categorie, "Escalier",
                jour.minusDays(1), Optional.of(jour), "essai", consigneeA, Optional.empty());
        consignes.ajouter(escalier);
        consignes.ajouter(new ConsigneDeSecurite(UUID.randomUUID(), paul, ici, categorie, "Échue", jour.minusDays(9),
                Optional.of(jour.minusDays(1)), "essai", Instant.now(), Optional.empty()));
        ContexteAutorisation contexte = new ContexteAutorisation("essai", ici, Set.of(), Set.of());

        assertThat(consignes.enVigueurPour(contexte, List.of(rose, paul), jour)).containsExactly(escalier);
        assertThat(consignes.enVigueurPour(contexte, List.of(), jour)).isEmpty();
        assertThatThrownBy(() -> consignes.retirer(escalier)).hasMessageContaining("Seule une consigne retirée");
        consignes.retirer(escalier.retirer("Rampe posée", "essai", Instant.now()));
        assertThatThrownBy(() -> consignes.retirer(escalier.retirer("Encore", "essai", Instant.now())))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(consignes.parIdentifiant(contexte, paul, escalier.identifiant())).isEmpty();
    }
}
