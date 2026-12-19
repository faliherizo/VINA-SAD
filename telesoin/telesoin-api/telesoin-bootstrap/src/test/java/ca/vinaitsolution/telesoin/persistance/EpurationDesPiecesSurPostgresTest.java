package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Critère 16.19 du Devis sur la vraie base (Liquibase 131, ADR-0091, US-442) : une catégorie de conservation vise
 * les pièces jointes d'une catégorie documentaire; l'épuration approuvée n'efface que ces pièces — leurs retraits et
 * leurs partages avec elles —, par une instruction de portée PIECES_JOINTES qui les nomme; le dossier, les autres
 * pièces et les autres catégories demeurent; le rapport nomme chaque pièce. Les verrous en ajout seul ne cèdent
 * qu'aux pièces nommées par l'instruction annoncée.
 */
@AutoConfigureMockMvc
@DisplayName("Épuration des pièces jointes par catégorie sur PostgreSQL (critère 16.19, ADR-0091)")
class EpurationDesPiecesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement ici, String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement ici, String qui) {
        return comme(requete, ici, qui, "ROLE_TS_ADMINISTRATION");
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete, int statut) throws Exception {
        String corps = mvc.perform(requete).andExpect(status().is(statut)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return corps.isBlank() ? null : JSON.readTree(corps);
    }

    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "PIEC4001%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private UUID usager(IdentifiantEtablissement ici) {
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Nom', 'Prénom', ?, 'SAISIE_MANUELLE', ?, 'essai')",
                usager, ici.code(), nam(), java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)),
                Timestamp.from(Instant.now()));
        return usager;
    }

    private UUID categorieDePiece(IdentifiantEtablissement ici, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/categorie-de-piece-jointe"), ici, "inf.essai",
                "ROLE_TS_INTERVENANT"), 200)) {
            if (valeur.get("code").asString().equals(code)) {
                return UUID.fromString(valeur.get("id").asString());
            }
        }
        throw new AssertionError("catégorie absente des semences : " + code);
    }

    private UUID piece(IdentifiantEtablissement ici, UUID usager, UUID categorie, Instant deposee) {
        UUID piece = UUID.randomUUID();
        jdbc.update("insert into piece_jointe (identifiant, etablissement, usager_id, categorie_valeur_id, titre, "
                + "nom_du_fichier, format, taille, empreinte, deposee_par, deposee_le) values (?, ?, ?, ?, 'Photo', "
                + "'photo.png', 'PNG', 10, ?, 'essai', ?)", piece, ici.code(), usager, categorie, "b".repeat(64),
                Timestamp.from(deposee));
        return piece;
    }

    /** Un mandat de partenaire, pour ouvrir des pièces à un partenaire (ADR-0080). */
    private UUID[] mandat(IdentifiantEtablissement ici, UUID usager, UUID service) {
        UUID partenaire = UUID.randomUUID();
        UUID entente = UUID.randomUUID();
        UUID mandat = UUID.randomUUID();
        Timestamp maintenant = Timestamp.from(Instant.now());
        jdbc.update("insert into partenaire (identifiant, etablissement, inscrit_par, inscrit_le) values (?, ?, 'essai', ?)",
                partenaire, ici.code(), maintenant);
        jdbc.update("insert into entente_partenaire (identifiant, partenaire_id, etablissement, reference, debut, "
                + "inscrite_par, inscrite_le) values (?, ?, ?, 'E-1', ?, 'essai', ?)", entente, partenaire, ici.code(),
                java.sql.Date.valueOf(LocalDate.of(2020, 1, 1)), maintenant);
        jdbc.update("insert into mandat_partenaire (identifiant, etablissement, partenaire_id, entente_id, orientation_id, "
                + "demande_id, usager_id, equipe_id, service_valeur_id, accepte_par, confie_le) values (?, ?, ?, ?, ?, ?, "
                + "?, ?, ?, 'julie', ?)", mandat, ici.code(), partenaire, entente, UUID.randomUUID(), UUID.randomUUID(),
                usager, UUID.randomUUID(), service, maintenant);
        return new UUID[] {mandat, partenaire};
    }

    private UUID partager(IdentifiantEtablissement ici, UUID[] mandat, UUID usager, UUID piece, boolean retire) {
        UUID partage = UUID.randomUUID();
        Timestamp maintenant = Timestamp.from(Instant.now());
        jdbc.update("insert into partage_piece_partenaire (identifiant, etablissement, mandat_id, partenaire_id, usager_id, "
                + "piece_id, partage_par, partage_le) values (?, ?, ?, ?, ?, ?, 'essai', ?)", partage, ici.code(),
                mandat[0], mandat[1], usager, piece, maintenant);
        if (retire) {
            jdbc.update("insert into retrait_partage_piece (partage_id, etablissement, usager_id, retire_par, retire_le, "
                    + "motif) values (?, ?, ?, 'essai', ?, 'Fin du mandat')", partage, ici.code(), usager, maintenant);
        }
        return partage;
    }

    private long compte(String sql, Object... parametres) {
        return jdbc.queryForObject(sql, Long.class, parametres);
    }

    /** La catégorie de conservation « Photos cliniques », administrée par l'établissement, et sa règle. */
    private void calendrierDesPhotos(IdentifiantEtablissement ici, int mois) throws Exception {
        lire(admin(get("/api/conservation/calendrier"), ici, "admin.a"), 200);
        JsonNode categorie = lire(admin(post("/api/administration/referentiels/categorie-de-conservation/valeurs"), ici,
                "admin.a").content(JSON.writeValueAsString(Map.of("code", "PHOTOS_CLINIQUES", "libelleFrancais",
                "Photos cliniques", "libelleAnglais", "Clinical photos", "attributs", Map.of("objetConserve",
                "PIECES_JOINTES", "categorieDePieceJointe", "PHOTO_CLINIQUE")))), 201);
        JsonNode calendrier = lire(admin(get("/api/conservation/calendrier"), ici, "admin.a"), 200);
        JsonNode photos = null;
        for (JsonNode vue : calendrier.get("categories")) {
            if (vue.get("identifiant").asString().equals(categorie.get("id").asString())) {
                photos = vue;
            }
        }
        assertThat(photos).isNotNull();
        assertThat(photos.get("categorieDePiece").asString()).isEqualTo("PHOTO_CLINIQUE");
        assertThat(photos.get("pointsDeDepartAdmis").get(0).asString()).isEqualTo("DATE_DU_DEPOT");
        lire(admin(post("/api/conservation/calendrier"), ici, "admin.a").content(JSON.writeValueAsString(Map.of(
                "categorie", categorie.get("id").asString(), "dureeMois", mois, "permanente", false,
                "pointDeDepart", "DATE_DU_DEPOT", "enVigueurLe", "2020-01-01",
                "referenceDApprobation", "Calendrier approuvé, règle 300-04"))), 201);
    }

    @Test
    @DisplayName("US-442 : seules les photos échues s'effacent, retraits et partages compris; le dossier et le reste demeurent")
    void photosEchuesEffacees() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        calendrierDesPhotos(ici, 24);
        UUID photo = categorieDePiece(ici, "PHOTO_CLINIQUE");
        UUID document = categorieDePiece(ici, "DOCUMENT_CLINIQUE");
        UUID louise = usager(ici);
        Instant ancien = Instant.now().minus(1000, ChronoUnit.DAYS);
        UUID echue = piece(ici, louise, photo, ancien);
        UUID recente = piece(ici, louise, photo, Instant.now().minus(30, ChronoUnit.DAYS));
        UUID autreCategorie = piece(ici, louise, document, ancien);
        jdbc.update("insert into piece_jointe_retrait (piece_id, etablissement, usager_id, retiree_par, retiree_le, motif) "
                + "values (?, ?, ?, 'essai', ?, 'Doublon')", echue, ici.code(), louise, Timestamp.from(Instant.now()));
        UUID[] mandat = mandat(ici, louise, photo);
        UUID partageEchu = partager(ici, mandat, louise, echue, true);
        UUID partageRecent = partager(ici, mandat, louise, recente, false);

        JsonNode proposee = lire(admin(post("/api/conservation/epurations"), ici, "admin.a"), 201);
        assertThat(proposee.get("elements")).hasSize(1);
        JsonNode element = proposee.get("elements").get(0);
        assertThat(element.get("objet").asString()).isEqualTo("PIECES_JOINTES");
        assertThat(element.get("usager").asString()).isEqualTo(louise.toString());
        assertThat(element.get("categorieDePiece").asString()).isEqualTo(photo.toString());
        assertThat(element.get("volume").asInt()).isOne();
        String identifiant = proposee.get("identifiant").asString();

        lire(admin(post("/api/conservation/epurations/" + identifiant + "/approbation"), ici, "admin.a")
                .content("{}"), 403);
        JsonNode executee = lire(admin(post("/api/conservation/epurations/" + identifiant + "/approbation"), ici,
                "admin.b").content("{}"), 200);

        JsonNode resultat = executee.get("rapport").get("resultats").get(0);
        assertThat(resultat.get("issue").asString()).isEqualTo("DETRUIT");
        assertThat(resultat.get("effaces")).hasSize(1);
        assertThat(resultat.get("effaces").get(0).asString()).isEqualTo(echue.toString());
        String instruction = resultat.get("instruction").asString();
        assertThat(compte("select count(*) from piece_jointe where identifiant = ?", echue)).isZero();
        assertThat(compte("select count(*) from piece_jointe_retrait where piece_id = ?", echue)).isZero();
        assertThat(compte("select count(*) from partage_piece_partenaire where identifiant = ?", partageEchu)).isZero();
        assertThat(compte("select count(*) from retrait_partage_piece where partage_id = ?", partageEchu)).isZero();
        assertThat(compte("select count(*) from piece_jointe where identifiant in (?, ?)", recente, autreCategorie))
                .as("la photo récente et le document demeurent").isEqualTo(2);
        assertThat(compte("select count(*) from partage_piece_partenaire where identifiant = ?", partageRecent)).isOne();
        assertThat(compte("select count(*) from usager where identifiant = ?", louise)).as("le dossier demeure").isOne();
        assertThat(jdbc.queryForObject("select portee from instruction_destruction where identifiant = ?::uuid",
                String.class, instruction)).isEqualTo("PIECES_JOINTES");
        assertThat(compte("select count(*) from piece_visee_par_destruction where instruction = ?::uuid and piece_id = ?",
                instruction, echue)).isOne();
        assertThat(compte("select count(*) from journal_effacement where instruction = ?::uuid", instruction)).isOne();
        assertThat(compte("select coalesce(sum(lignes), 0) from journal_effacement_table where instruction = ?::uuid "
                + "and sort = 'EFFACEE'", instruction)).isEqualTo(4);
        assertThat(compte("select count(*) from element_efface_d_epuration where element = ?", echue)).isOne();
        assertThat(lire(admin(get("/api/conservation/epurations/" + identifiant), ici, "admin.c"), 200)
                .get("rapport").get("resultats").get(0).get("effaces").get(0).asString()).isEqualTo(echue.toString());
        assertThat(lire(admin(get("/api/destructions"), ici, "admin.c"), 200).get(0).get("pieces").get(0).asString())
                .isEqualTo(echue.toString());
    }

    @Test
    @DisplayName("les verrous ne cèdent qu'aux pièces nommées par l'instruction annoncée, de portée PIECES_JOINTES")
    void verrousCibles() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID photo = categorieDePiece(ici, "PHOTO_CLINIQUE");
        UUID louise = usager(ici);
        UUID nommee = piece(ici, louise, photo, Instant.now());
        UUID autre = piece(ici, louise, photo, Instant.now());
        UUID instruction = UUID.randomUUID();
        jdbc.update("insert into instruction_destruction (identifiant, etablissement, portee, usager, donnee_par, "
                + "recue_le, echeance, consignee_par, consignee_a) values (?, ?, 'PIECES_JOINTES', ?, 'Épuration', ?, ?, "
                + "'admin.b', ?)", instruction, ici.code(), louise, java.sql.Date.valueOf(LocalDate.now()),
                java.sql.Date.valueOf(LocalDate.now()), Timestamp.from(Instant.now()));
        jdbc.update("insert into piece_visee_par_destruction (instruction, piece_id, etablissement, usager) "
                + "values (?, ?, ?, ?)", instruction, nommee, ici.code(), louise);
        TransactionTemplate transaction = new TransactionTemplate(transactions);

        assertThatThrownBy(() -> jdbc.update("delete from piece_jointe where identifiant = ?", nommee))
                .as("sans annonce, rien ne cède").hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class,
                    instruction.toString());
            jdbc.update("delete from piece_jointe where identifiant = ?", autre);
        })).as("une pièce que l'instruction ne nomme pas reste verrouillée").hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class,
                    instruction.toString());
            jdbc.update("update piece_jointe set titre = 'x' where identifiant = ?", nommee);
        })).as("une modification n'est jamais admise").hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class,
                    instruction.toString());
            jdbc.update("insert into piece_jointe_retrait (piece_id, etablissement, usager_id, retiree_par, retiree_le, "
                    + "motif) values (?, ?, ?, 'essai', now(), 'x')", autre, ici.code(), louise);
            jdbc.update("delete from piece_jointe_retrait where piece_id = ?", autre);
        })).as("le retrait d'une pièce non nommée reste verrouillé").hasMessageContaining("ajout seul");
        transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class,
                    instruction.toString());
            assertThat(jdbc.update("delete from piece_jointe where identifiant = ?", nommee)).isOne();
            etat.setRollbackOnly();
        });
        assertThat(compte("select count(*) from piece_jointe where identifiant in (?, ?)", nommee, autre)).isEqualTo(2);
        assertThatThrownBy(() -> jdbc.update("update piece_visee_par_destruction set usager = ? where instruction = ?",
                UUID.randomUUID(), instruction)).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("insert into instruction_destruction (identifiant, etablissement, portee, "
                + "usager, donnee_par, recue_le, echeance, consignee_par, consignee_a) values (?, ?, 'PIECES_JOINTES', null, "
                + "'x', now(), now(), 'x', now())", UUID.randomUUID(), ici.code()))
                .as("une instruction de pièces nomme son usager").hasMessageContaining("usager_selon_portee");
    }
}
