package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Critère 16.19 du Devis sur la vraie base (Liquibase 132, ADR-0092, US-443) : une règle du dossier qui dit
 * « archiver »; l'épuration approuvée par une autre personne scelle le paquet du dossier (export ZIP), le dépose à
 * l'entrepôt et marque le dossier archivé, en ajout seul; le rapport le nomme; la liste courante l'écarte, le filtre
 * « archivés » le montre; le paquet se relit, empreinte revérifiée; une écriture à son dossier est refusée par la
 * garde centrale de lecture seule, appliquée par l'aspect aux vrais cas d'utilisation.
 *
 * <p>L'entrepôt est ici en mémoire et le service de clés n'enveloppe pas : l'un et l'autre sont éprouvés contre
 * leur bac à sable ailleurs (PiecesJointesSurPostgresTest, ServiceDeClesAzureKeyVaultTest).
 */
@AutoConfigureMockMvc
@DisplayName("Archivage, conservation semi-active, sur PostgreSQL (critère 16.19, ADR-0092)")
class ArchivageSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotArchives archives;

    /** L'entrepôt en mémoire et un service de clés qui n'enveloppe pas. */
    @TestConfiguration
    static class EntrepotDEssai {

        @Bean
        @Primary
        EntrepotDeDocuments entrepotEnMemoire() {
            Map<String, byte[]> contenus = new ConcurrentHashMap<>();
            return new EntrepotDeDocuments() {
                @Override
                public void deposer(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece,
                                    byte[] chiffre) {
                    contenus.put(etablissement.code() + "/" + usager.valeur() + "/" + piece, chiffre.clone());
                }

                @Override
                public byte[] lire(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece) {
                    byte[] lu = contenus.get(etablissement.code() + "/" + usager.valeur() + "/" + piece);
                    if (lu == null) {
                        throw new RessourceIntrouvable("Contenu introuvable.");
                    }
                    return lu.clone();
                }

                @Override
                public int effacerLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
                    return effacer(etablissement.code() + "/" + usager.valeur() + "/");
                }

                @Override
                public int effacerLEtablissement(IdentifiantEtablissement etablissement) {
                    return effacer(etablissement.code() + "/");
                }

                @Override
                public int effacerDesPieces(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                            Set<UUID> pieces) {
                    return 0;
                }

                private int effacer(String prefixe) {
                    int avant = contenus.size();
                    contenus.keySet().removeIf(cle -> cle.startsWith(prefixe));
                    return avant - contenus.size();
                }
            };
        }

        @Bean
        @Primary
        ServiceDeCles serviceDeClesDEssai() {
            return new ServiceDeCles() {
                @Override
                public CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees) {
                    return new CleEnveloppee("essai/" + etablissement.code(), cleDeDonnees);
                }

                @Override
                public byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle) {
                    return cle.octets();
                }

                @Override
                public String pivoter(IdentifiantEtablissement etablissement) {
                    return "essai/" + etablissement.code();
                }

                @Override
                public void detruire(IdentifiantEtablissement etablissement) {
                    // Rien à détruire : aucune clé n'est créée.
                }
            };
        }
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement ici, String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement ici, String qui) {
        return comme(requete, ici, qui, "ROLE_TS_ADMINISTRATION");
    }

    private MockHttpServletResponse reponse(MockHttpServletRequestBuilder requete, int statut) throws Exception {
        return mvc.perform(requete).andExpect(status().is(statut)).andReturn().getResponse();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete, int statut) throws Exception {
        String corps = reponse(requete, statut).getContentAsString(StandardCharsets.UTF_8);
        return corps.isBlank() ? null : JSON.readTree(corps);
    }

    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "ARCH4001%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private UUID usager(IdentifiantEtablissement ici, String nom, LocalDate inscrit) {
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, ?, 'Prénom', ?, 'SAISIE_MANUELLE', ?, 'essai')",
                usager, ici.code(), nam(), nom, java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)),
                Timestamp.valueOf(inscrit.atTime(12, 0)));
        return usager;
    }

    private static JsonNode manifeste(byte[] zip) throws java.io.IOException {
        try (java.util.zip.ZipInputStream lu = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            for (java.util.zip.ZipEntry entree = lu.getNextEntry(); entree != null; entree = lu.getNextEntry()) {
                if ("manifeste.json".equals(entree.getName())) {
                    return JSON.readTree(lu.readAllBytes());
                }
            }
        }
        throw new AssertionError("Le paquet n'a pas de manifeste.");
    }

    private long compte(String sql, Object... parametres) {
        return jdbc.queryForObject(sql, Long.class, parametres);
    }

    /** ADR-0138 : la durée et le lieu de l'archive, fixés par l'API des paramètres comme à l'écran Paramètres. */
    private void reglagesDArchivage(IdentifiantEtablissement ici) throws Exception {
        for (Map.Entry<String, String> reglage : Map.of("archivageDureeMois", "120", "archivageLieu",
                "REMISE_HORS_PLATEFORME", "archivageDestination", "BAnQ — versement").entrySet()) {
            reponse(admin(put("/api/administration/parametres/conservation/" + reglage.getKey()), ici, "admin.a")
                    .content(JSON.writeValueAsString(Map.of("valeur", reglage.getValue()))), 200);
        }
    }

    /** La règle du dossier de l'usager : 24 mois après l'inscription, puis archiver. */
    private void regleDArchivage(IdentifiantEtablissement ici) throws Exception {
        JsonNode calendrier = lire(admin(get("/api/conservation/calendrier"), ici, "admin.a"), 200);
        assertThat(calendrier.get("archivage").get("completes").asBoolean()).as("défaut : rien n'est déclaré")
                .isFalse();
        JsonNode refus = lire(admin(post("/api/conservation/calendrier"), ici, "admin.a").content(
                JSON.writeValueAsString(Map.of("categorie", calendrier.get("categories").get(0).get("identifiant")
                        .asString(), "dureeMois", 24, "permanente", false, "pointDeDepart", "INSCRIPTION",
                        "enVigueurLe", "2020-01-01", "referenceDApprobation", "Calendrier approuvé, règle 100-12",
                        "aLEcheance", "ARCHIVER"))), 422);
        assertThat(refus.get("detail").asString()).contains("réglages d'archivage", "incomplets");
        reglagesDArchivage(ici);
        calendrier = lire(admin(get("/api/conservation/calendrier"), ici, "admin.a"), 200);
        assertThat(calendrier.get("archivage").get("completes").asBoolean()).isTrue();
        String dossier = null;
        for (JsonNode vue : calendrier.get("categories")) {
            if ("DOSSIER_DE_L_USAGER".equals(vue.path("objet").asString())) {
                dossier = vue.get("identifiant").asString();
            }
        }
        assertThat(dossier).isNotNull();
        assertThat(calendrier.get("actionsALEcheance")).hasSize(2);
        lire(admin(post("/api/conservation/calendrier"), ici, "admin.a").content(JSON.writeValueAsString(Map.of(
                "categorie", dossier, "dureeMois", 24, "permanente", false, "pointDeDepart", "INSCRIPTION",
                "enVigueurLe", "2020-01-01", "referenceDApprobation", "Calendrier approuvé, règle 100-12",
                "aLEcheance", "ARCHIVER"))), 201);
    }

    @Test
    @DisplayName("US-443 : le dossier échu est scellé, rangé, marqué archivé; relu; retiré des listes; en lecture seule")
    void archivageDeBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        regleDArchivage(ici);
        UUID ancien = usager(ici, "Archivé", LocalDate.of(2020, 1, 1));
        UUID courant = usager(ici, "Courant", LocalDate.now().minusDays(10));

        JsonNode proposee = lire(admin(post("/api/conservation/epurations"), ici, "admin.a"), 201);
        assertThat(proposee.get("elements")).hasSize(1);
        assertThat(proposee.get("elements").get(0).get("aLEcheance").asString()).isEqualTo("ARCHIVER");
        assertThat(proposee.get("elements").get(0).get("usager").asString()).isEqualTo(ancien.toString());
        String identifiant = proposee.get("identifiant").asString();
        assertThat(compte("select count(*) from element_d_epuration where proposition = ?::uuid "
                + "and a_l_echeance = 'ARCHIVER'", identifiant)).isOne();

        JsonNode executee = lire(admin(post("/api/conservation/epurations/" + identifiant + "/approbation"), ici,
                "admin.b").content("{}"), 200);

        JsonNode resultat = executee.get("rapport").get("resultats").get(0);
        assertThat(resultat.get("issue").asString()).isEqualTo("ARCHIVE");
        assertThat(executee.get("rapport").get("archives").asInt()).isOne();
        String empreinte = resultat.get("paquet").get("empreinte").asString();
        assertThat(resultat.get("detail").asString()).contains(ancien.toString(), empreinte);
        assertThat(resultat.get("paquet").get("chiffre").asBoolean()).isFalse();
        assertThat(compte("select count(*) from usager where identifiant = ?", ancien)).as("rien n'est détruit").isOne();
        assertThat(compte("select count(*) from element_archive where usager_id = ? and empreinte = ?", ancien,
                empreinte)).isOne();
        // ADR-0138 : la durée et le lieu sont inscrits à l'archive, et relus de la base.
        assertThat(compte("select count(*) from element_archive where usager_id = ? and duree_mois = 120 and not "
                + "permanente and lieu = 'REMISE_HORS_PLATEFORME' and destination = 'BAnQ — versement' and "
                + "conserver_jusqu_au between current_date + interval '119 months' and current_date + interval '121 months'", ancien)).isOne();
        assertThat(resultat.get("detail").asString()).contains("Archive conservée 120 mois, jusqu'au");

        // Le rapport relu de la base nomme le paquet.
        JsonNode relu = lire(admin(get("/api/conservation/epurations/" + identifiant), ici, "admin.a"), 200);
        assertThat(relu.get("rapport").get("resultats").get(0).get("paquet").get("empreinte").asString())
                .isEqualTo(empreinte);

        JsonNode archives = lire(admin(get("/api/conservation/archives"), ici, "admin.a"), 200);
        assertThat(archives).hasSize(1);
        assertThat(archives.get(0).get("usager").asString()).isEqualTo(ancien.toString());
        assertThat(archives.get(0).get("nomAffichage").asString()).startsWith("Archivé");
        assertThat(archives.get(0).get("conservation").get("dureeMois").asInt()).isEqualTo(120);
        assertThat(archives.get(0).get("conservation").get("lieu").asString()).isEqualTo("REMISE_HORS_PLATEFORME");
        assertThat(archives.get(0).get("conservation").get("destination").asString()).isEqualTo("BAnQ — versement");
        MockHttpServletResponse paquet = reponse(admin(get("/api/conservation/archives/" + ancien + "/paquet"), ici,
                "admin.a"), 200);
        assertThat(paquet.getContentType()).isEqualTo("application/zip");
        assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(paquet.getContentAsByteArray()))).isEqualTo(empreinte);
        assertThat(manifeste(paquet.getContentAsByteArray()).get("conservationDeLArchive").get("lieu").asString())
                .as("le manifeste du paquet réel inscrit le lieu").isEqualTo("REMISE_HORS_PLATEFORME");
        assertThat(compte("select count(*) from journal_utilisation where usager_id = ? and acte = "
                + "'TELECHARGER_UNE_ARCHIVE'", ancien)).as("relecture journalisée").isOne();
        reponse(comme(get("/api/conservation/archives/" + ancien + "/paquet"), ici, "inf.essai",
                "ROLE_TS_INTERVENANT"), 403);

        String deuxRoles = "ROLE_TS_ADMINISTRATION,ROLE_TS_INSCRIPTION";
        JsonNode registre = lire(comme(get("/api/registre-usagers"), ici, "admin.a", deuxRoles), 200);
        assertThat(registre.get("elements")).extracting(ligne -> ligne.get("identifiant").asString())
                .contains(courant.toString()).doesNotContain(ancien.toString());
        JsonNode filtre = lire(comme(get("/api/registre-usagers").param("archives", "true"), ici, "admin.a",
                deuxRoles), 200);
        assertThat(filtre.get("elements")).extracting(ligne -> ligne.get("identifiant").asString())
                .containsExactly(ancien.toString());

        JsonNode refus = lire(comme(post("/api/dossier-sante/usagers/" + ancien + "/pieces-jointes/"
                + UUID.randomUUID() + "/retrait"), ici, "inf.essai", "ROLE_TS_INTERVENANT")
                .content("{\"motif\":\"Doublon\"}"), 422);
        assertThat(refus.get("detail").asString()).contains("archivé", "lecture seule");
        assertThat(compte("select count(*) from journal_utilisation where usager_id = ? and acte = "
                + "'RETIRER_UNE_PIECE_JOINTE' and reussi = false", ancien)).as("refus journalisé").isOne();
        lire(comme(post("/api/dossier-sante/usagers/" + courant + "/pieces-jointes/" + UUID.randomUUID()
                + "/retrait"), ici, "inf.essai", "ROLE_TS_INTERVENANT").content("{\"motif\":\"Doublon\"}"), 404);

        JsonNode suivante = lire(admin(post("/api/conservation/epurations"), ici, "admin.a"), 422);
        assertThat(suivante.get("detail").asString()).contains("déjà archivé");
    }

    @Test
    @DisplayName("le registre des dossiers archivés est en ajout seul, imposé par la base")
    void ajoutSeul() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        regleDArchivage(ici);
        UUID ancien = usager(ici, "Archivé", LocalDate.of(2020, 1, 1));
        String identifiant = lire(admin(post("/api/conservation/epurations"), ici, "admin.a"), 201)
                .get("identifiant").asString();
        lire(admin(post("/api/conservation/epurations/" + identifiant + "/approbation"), ici, "admin.b")
                .content("{}"), 200);

        // Un second archivage du même dossier se heurte à l'unicité (établissement, usager) : refus métier rédigé,
        // et non une erreur technique de clé dupliquée.
        assertThatThrownBy(() -> archives.archiver(archives.de(ici, ancien).orElseThrow()))
                .isInstanceOf(RegleMetierViolee.class).hasMessage("Le dossier de cet usager est déjà archivé.");
        assertThatThrownBy(() -> jdbc.update("update element_archive set nom_du_fichier = 'autre.zip' where usager_id = ?",
                ancien)).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("update element_archive set destination = 'ailleurs' where usager_id = ?",
                ancien)).as("ADR-0138 : la durée et le lieu ne se réécrivent pas").hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from element_archive where usager_id = ?", ancien))
                .hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("update regle_de_conservation set a_l_echeance = 'DETRUIRE' "
                + "where etablissement = ?", ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("insert into element_d_epuration (proposition, rang, etablissement, objet, "
                + "usager, echeance, volume, fondement, a_l_echeance) values (?::uuid, 9, ?, 'JOURNAL_D_UTILISATION', "
                + "null, current_date, 1, 'v', 'ARCHIVER')", identifiant, ici.code()))
                .hasMessageContaining("ck_element_d_epuration_a_l_echeance");
    }
}
