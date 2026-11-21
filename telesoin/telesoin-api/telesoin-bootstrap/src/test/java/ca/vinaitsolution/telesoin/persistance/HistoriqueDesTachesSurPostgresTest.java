package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.NoteDeRealisation;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tache.TransitionDeTache;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * DYN-08 — sur la vraie base : l'historique des transitions d'une tâche est en ajout seul. Chaque pas
 * ajoute exactement une ligne, motif compris; réenregistrer la tâche n'en réécrit aucune (même version
 * de ligne PostgreSQL, {@code xmin}); la base refuse toute modification, suppression ou troncature,
 * sauf celles d'une destruction sur instruction en cours (Liquibase 067, mêmes exceptions que 062).
 */
@DisplayName("Historique des tâches en ajout seul sur PostgreSQL (DYN-08)")
class HistoriqueDesTachesSurPostgresTest extends SurPostgresReel {

    private static final DefinitionDeCycleDeVie PAR_DEFAUT = DefinitionDeCycleDeVie.publier(
            CycleDeVieDesTaches.DECLARATION, CycleDeVieDesTaches.DECLARATION.parDefaut(),
            new DefinitionDeCycleDeVie.Publication(1, "plateforme", Instant.EPOCH, permission -> true));

    @Autowired private DepotTaches taches;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        contexte = contexteDe(etablissement);
    }

    private static ContexteAutorisation contexteDe(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("inf.essai", etablissement, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private Tache ouvrir(IdentifiantUsager usager) {
        return Tache.ouvrir(new Tache.Ouverture(usager, etablissement, "Rappeler pour la saturation", t0,
                "inf.tremblay", null, OrigineTache.MANUELLE, null, "inf.tremblay"), PAR_DEFAUT, t0);
    }

    /** Identité de chaque ligne : identifiant → rang, motif et version PostgreSQL de la ligne. */
    private Map<String, String> lignes(UUID tache) {
        return jdbc.query("select identifiant, rang, motif, xmin from tache_transition where tache_id = ?", rs -> {
            Map<String, String> resultat = new TreeMap<>();
            while (rs.next()) {
                resultat.put(rs.getString(1), rs.getInt(2) + "/" + rs.getString(3) + "@" + rs.getString(4));
            }
            return resultat;
        }, tache);
    }

    @Test
    @DisplayName("chaque pas ajoute exactement une ligne, avec son motif; réenregistrer ne réécrit rien")
    void ajoutSeul() {
        Tache tache = ouvrir(new IdentifiantUsager(UUID.randomUUID()));
        taches.enregistrer(tache);
        taches.enregistrer(tache);
        Map<String, String> ouverte = lignes(tache.identifiant());

        Tache relue = taches.tache(contexte, tache.identifiant()).orElseThrow();
        relue.transiter(PAR_DEFAUT, new Tache.Passage("DEMARRER", "Usager joint au téléphone", "inf.tremblay",
                t0.plusSeconds(60)));
        taches.enregistrer(relue);
        taches.enregistrer(relue);
        Map<String, String> demarree = lignes(tache.identifiant());
        relue.transiter(PAR_DEFAUT, new Tache.Passage("ANNULER", "Doublon d'une autre demande", "inf.lavoie",
                t0.plusSeconds(120)));
        taches.enregistrer(relue);
        Map<String, String> annulee = lignes(tache.identifiant());

        assertThat(ouverte).hasSize(1);
        assertThat(demarree).hasSize(2).containsAllEntriesOf(ouverte);
        assertThat(annulee).hasSize(3).containsAllEntriesOf(demarree);
        List<TransitionDeTache> historique = taches.historique(contexte, tache.identifiant()).transitions();
        assertThat(historique).extracting(TransitionDeTache::transition).containsExactly(null, "DEMARRER", "ANNULER");
        assertThat(historique).extracting(TransitionDeTache::motif)
                .containsExactly(null, "Usager joint au téléphone", "Doublon d'une autre demande");
        assertThat(historique.get(2)).isEqualTo(new TransitionDeTache(historique.get(2).identifiant(), "EN_COURS",
                "ANNULEE", "ANNULER", 1, "inf.lavoie", t0.plusSeconds(120), "Doublon d'une autre demande"));
        assertThat(taches.historique(contexte, tache.identifiant()).estComplet(relue.position())).isTrue();
    }

    @Test
    @DisplayName("l'historique d'une tâche n'est lu que dans son établissement")
    void cloisonne() {
        Tache tache = ouvrir(new IdentifiantUsager(UUID.randomUUID()));
        taches.enregistrer(tache);

        assertThat(taches.historique(contexteDe(nouvelEtablissement()), tache.identifiant()).transitions()).isEmpty();
        assertThat(taches.historique(contexte, tache.identifiant()).transitions()).hasSize(1);
    }

    @Test
    @DisplayName("un pas fait sur une tâche relue avant un autre s'ajoute après lui, sans rien réécrire")
    void rangUnique() {
        Tache tache = ouvrir(new IdentifiantUsager(UUID.randomUUID()));
        taches.enregistrer(tache);
        Tache premiere = taches.tache(contexte, tache.identifiant()).orElseThrow();
        Tache seconde = taches.tache(contexte, tache.identifiant()).orElseThrow();
        premiere.transiter(PAR_DEFAUT, new Tache.Passage("DEMARRER", null, "inf.tremblay", t0));
        seconde.transiter(PAR_DEFAUT, new Tache.Passage("TERMINER", null, "inf.lavoie", t0,
                new NoteDeRealisation("Usager joint", null, t0)));
        taches.enregistrer(premiere);

        // La seconde ne relit pas l'historique de la première : elle voit un rang déjà pris. Le rang
        // est calculé à l'écriture sur ce qui est en base, d'où une ligne de plus — jamais une
        // ligne réécrite.
        taches.enregistrer(seconde);
        assertThat(lignes(tache.identifiant())).hasSize(3);
        assertThat(jdbc.queryForList("select rang from tache_transition where tache_id = ? order by rang",
                Integer.class, tache.identifiant())).containsExactly(1, 2, 3);
    }

    /* La base est partagée par tous les essais : une instruction qui passerait serait annulée. */
    private void annule(String instruction) {
        new TransactionTemplate(transactions).executeWithoutResult(etat -> {
            etat.setRollbackOnly();
            jdbc.execute(instruction);
        });
    }

    @Test
    @DisplayName("la base refuse toute modification, suppression ou troncature directe : chaque ligne est immuable")
    void baseRefuse() {
        taches.enregistrer(ouvrir(new IdentifiantUsager(UUID.randomUUID())));

        assertThatThrownBy(() -> annule("update tache_transition set motif = 'x'"))
                .hasMessageContaining("immuable").hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> annule("delete from tache_transition")).hasMessageContaining("immuable");
        assertThatThrownBy(() -> annule("truncate tache_transition cascade")).hasMessageContaining("immuable");
    }

    private String instructionPourUsager(IdentifiantUsager usager) {
        UUID instruction = UUID.randomUUID();
        jdbc.update("insert into instruction_destruction (identifiant, etablissement, portee, usager, donnee_par, "
                        + "recue_le, echeance, consignee_par, consignee_a) values (?, ?, 'USAGER', ?, 'Marie Côté', ?, ?, "
                        + "'exploitation', ?)", instruction, etablissement.code(), usager.valeur(),
                java.sql.Date.valueOf(LocalDate.now()), java.sql.Date.valueOf(LocalDate.now()),
                Timestamp.from(Instant.now()));
        return instruction.toString();
    }

    private long compter(IdentifiantUsager usager) {
        return jdbc.queryForObject("select count(*) from tache_transition where usager_id = ?", Long.class,
                usager.valeur());
    }

    @Test
    @DisplayName("une destruction d'usager sur instruction n'ouvre que ses lignes, et ne permet aucune modification")
    void destructionDUsager() {
        IdentifiantUsager vise = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantUsager autre = new IdentifiantUsager(UUID.randomUUID());
        taches.enregistrer(ouvrir(vise));
        taches.enregistrer(ouvrir(autre));
        String instruction = instructionPourUsager(vise);
        TransactionTemplate transaction = new TransactionTemplate(transactions);

        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class, instruction);
            jdbc.update("delete from tache_transition where usager_id = ?", autre.valeur());
        })).as("un autre usager").hasMessageContaining("immuable");
        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class, instruction);
            jdbc.update("update tache_transition set motif = 'x' where usager_id = ?", vise.valeur());
        })).as("une modification n'est jamais admise").hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.update("delete from tache_transition where usager_id = ?", vise.valeur()))
                .as("sans annonce").hasMessageContaining("immuable");

        transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class, instruction);
            jdbc.update("delete from tache_transition where usager_id = ?", vise.valeur());
        });
        assertThat(compter(vise)).isZero();
        assertThat(compter(autre)).isOne();
    }

    /** La reprise de Liquibase 067, telle qu'écrite au journal des modifications. */
    private static String reprise() throws IOException {
        try (InputStream source = HistoriqueDesTachesSurPostgresTest.class
                .getResourceAsStream("/db/changelog/067-historique-des-taches.sql")) {
            String texte = new String(source.readAllBytes(), StandardCharsets.UTF_8);
            int debut = texte.indexOf("insert into tache_transition");
            return texte.substring(debut, texte.indexOf(';', debut));
        }
    }

    /** Heure murale UTC, comme Hibernate l'écrit et la relit (hibernate.jdbc.time_zone). */
    private static Timestamp enUtc(Instant instant) {
        return Timestamp.valueOf(java.time.LocalDateTime.ofInstant(instant, java.time.ZoneOffset.UTC));
    }

    private UUID tacheSansHistorique(int version, String etat) {
        UUID tache = UUID.randomUUID();
        jdbc.update("insert into tache (identifiant, usager_id, etablissement, libelle, echeance, assigne_a, etat, "
                        + "origine, cree_par, creee_a, etat_du_cycle, version_du_cycle) values (?, ?, ?, 'Reprise', ?, "
                        + "'inf.tremblay', ?, 'MANUELLE', 'inf.ancien', ?, ?, ?)", tache, UUID.randomUUID(),
                etablissement.code(), enUtc(t0), etat, enUtc(t0.minusSeconds(3600)), etat, version);
        return tache;
    }

    @Test
    @DisplayName("la reprise n'invente rien : une ligne d'ouverture si l'état initial est certain, sinon aucune")
    void reprise067() throws IOException {
        // La version 2 de cet établissement s'ouvre sur « NOUVELLE » : seule la version publiée le dit.
        UUID version2 = UUID.randomUUID();
        jdbc.update("insert into cycle_de_vie_version (id, etablissement, objet, version, etat_initial, publie_par, "
                + "publie_a) values (?, ?, 'tache', 2, 'NOUVELLE', 'admin', ?)", version2, etablissement.code(),
                Timestamp.from(t0));
        UUID avantDyn08 = tacheSansHistorique(1, "FAITE");
        UUID sousLaVersion2 = tacheSansHistorique(2, "EN_COURS");
        UUID versionInconnue = tacheSansHistorique(3, "A_FAIRE");
        Tache dejaTenue = ouvrir(new IdentifiantUsager(UUID.randomUUID()));
        taches.enregistrer(dejaTenue);
        String requete = reprise();

        TransactionTemplate transaction = new TransactionTemplate(transactions);
        transaction.executeWithoutResult(etat -> {
            etat.setRollbackOnly();
            jdbc.execute(requete);
            assertThat(taches.historique(contexte, avantDyn08).transitions()).singleElement().isEqualTo(
                    new TransitionDeTache(avantDyn08, null, "A_FAIRE", null, 1, "inf.ancien", t0.minusSeconds(3600), null));
            assertThat(taches.historique(contexte, sousLaVersion2).transitions())
                    .extracting(TransitionDeTache::vers).containsExactly("NOUVELLE");
            assertThat(taches.historique(contexte, versionInconnue).transitions()).as("état initial incertain").isEmpty();
            assertThat(taches.historique(contexte, dejaTenue.identifiant()).transitions())
                    .as("une tâche qui a déjà son historique n'est pas reprise").hasSize(1);
            assertThat(taches.historique(contexte, avantDyn08).estComplet(
                    new ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle("FAITE", 1)))
                    .as("close avant la conservation : l'historique se dit incomplet").isFalse();
        });
    }

    @Test
    @DisplayName("un cycle configuré : chaque ligne nomme sa transition et sa version")
    void cycleConfigure() {
        DefinitionDeCycleDeVie avecValidation = DefinitionDeCycleDeVie.publier(CycleDeVieDesTaches.DECLARATION,
                new DefinitionDeCycleDeVie.Contenu("NOUVELLE",
                        List.of(new EtatDuCycle("NOUVELLE", "Nouvelle", "A_FAIRE"),
                                new EtatDuCycle("A_VALIDER", "À valider", "EN_COURS"),
                                new EtatDuCycle("VALIDEE", "Validée", "FAITE")),
                        List.of(new TransitionDuCycle("SOUMETTRE", "Soumettre", "NOUVELLE", "A_VALIDER", "p.q.r", true),
                                new TransitionDuCycle("RENVOYER", "Renvoyer", "A_VALIDER", "NOUVELLE", "p.q.r", true),
                                new TransitionDuCycle("VALIDER", "Valider", "A_VALIDER", "VALIDEE", "p.q.r", false))),
                new DefinitionDeCycleDeVie.Publication(2, "admin", t0, permission -> true));
        Tache tache = Tache.ouvrir(new Tache.Ouverture(new IdentifiantUsager(UUID.randomUUID()), etablissement,
                "Ajuster la médication", t0, "inf.tremblay", null, OrigineTache.MANUELLE, null, "inf.tremblay"),
                avecValidation, t0);
        tache.transiter(avecValidation, new Tache.Passage("SOUMETTRE", "Dose à revoir", "inf.tremblay", t0));
        tache.transiter(avecValidation, new Tache.Passage("RENVOYER", "Posologie incomplète", "dr.gagnon", t0));
        taches.enregistrer(tache);

        assertThat(taches.historique(contexte, tache.identifiant()).transitions())
                .extracting(TransitionDeTache::de, TransitionDeTache::vers, TransitionDeTache::motif,
                        TransitionDeTache::versionDuCycle)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(null, "NOUVELLE", null, 2),
                        org.assertj.core.groups.Tuple.tuple("NOUVELLE", "A_VALIDER", "Dose à revoir", 2),
                        org.assertj.core.groups.Tuple.tuple("A_VALIDER", "NOUVELLE", "Posologie incomplète", 2));
    }
}
