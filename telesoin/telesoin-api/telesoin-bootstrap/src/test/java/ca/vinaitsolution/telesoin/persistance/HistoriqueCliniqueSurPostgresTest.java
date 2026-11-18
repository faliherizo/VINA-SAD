package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.TransitionAlerte;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.Recommandation;
import ca.vinaitsolution.telesoin.domain.interpretation.RevueProfessionnelle;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.TransitionSuivi;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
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
 * FONC-T02 — sur la vraie base : l'historique clinique (transitions d'alerte et de suivi, éléments
 * de synthèse) est en ajout seul. Réenregistrer un agrégat n'efface ni ne réécrit aucune de ses
 * lignes : mêmes identifiants, mêmes horodatages, même version de ligne PostgreSQL ({@code xmin},
 * qui change à toute modification). La base refuse elle-même toute modification ou suppression
 * directe, sauf celle d'une destruction sur instruction en cours (Liquibase 062).
 */
@DisplayName("Historique clinique en ajout seul sur PostgreSQL (FONC-T02)")
class HistoriqueCliniqueSurPostgresTest extends SurPostgresReel {

    private static final List<String> TABLES = List.of("alerte_transition", "episode_suivi_transition",
            "synthese_observation", "synthese_piste", "synthese_piste_element", "synthese_recommandation");

    @Autowired private DepotAlertes alertes;
    @Autowired private ConsulterLesReferentiels referentiels;
    @Autowired private DepotEpisodesSuivi episodes;
    @Autowired private DepotSyntheses syntheses;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        contexte = new ContexteAutorisation("inf.essai", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    /** Identité de chaque ligne : identifiant → horodatage et version PostgreSQL de la ligne. */
    private Map<String, String> lignes(String requete, Object... parametres) {
        return jdbc.query(requete, rs -> {
            Map<String, String> resultat = new TreeMap<>();
            while (rs.next()) {
                resultat.put(rs.getString(1), rs.getString(2) + "@" + rs.getString(3));
            }
            return resultat;
        }, parametres);
    }

    private Map<String, String> transitionsDAlerte(UUID alerte) {
        return lignes("select id, survenue_a, xmin from alerte_transition where alerte_id = ?", alerte);
    }

    private Map<String, String> transitionsDEpisode(UUID episode) {
        return lignes("select id, survenue_a, xmin from episode_suivi_transition where episode_id = ?", episode);
    }

    private Alerte alerte(IdentifiantUsager usager) {
        return Alerte.generer(new SignalementAlerte(usager, etablissement, "SPO2-BAS", "Saturation à 87 %",
                NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE, new BigDecimal("87"), Seuil.auMoins(92), 1,
                null, null), t0);
    }

    private SyntheseClinique synthese(IdentifiantUsager usager, RevueProfessionnelle revue, UUID identifiant) {
        return new SyntheseClinique(identifiant, usager, etablissement,
                SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, t0, t0.minus(Duration.ofDays(3)), t0, 4,
                NiveauDePreoccupation.A_SURVEILLER, "Saturation en baisse.", "Vos mesures sont à surveiller.",
                List.of(new Observation("Saturation", "Baisse de 3 points", "4 mesures")),
                List.of(new PisteClinique("Exacerbation possible", "Baisse continue",
                        PisteClinique.Certitude.MODEREE, List.of("Toux", "Expectorations"))),
                List.of(new Recommandation("Appeler l'usager", Duration.ofHours(24), "Baisse continue")),
                "local-1", revue);
    }

    @Test
    @DisplayName("réenregistrer une alerte n'ajoute que ses nouvelles transitions; les anciennes restent intactes")
    void transitionsDAlerte() {
        Alerte alerte = alerte(new IdentifiantUsager(UUID.randomUUID()));
        alertes.enregistrer(alerte);
        Map<String, String> generee = transitionsDAlerte(alerte.identifiant());

        Alerte relue = alertes.parIdentifiant(contexte, alerte.identifiant()).orElseThrow();
        relue.consulter("inf.tremblay", t0.plusSeconds(60));
        alertes.enregistrer(relue);
        alertes.enregistrer(relue);
        Map<String, String> consultee = transitionsDAlerte(alerte.identifiant());
        relue.prendreEnCharge("inf.tremblay", t0.plusSeconds(120));
        relue.fermer(referentiels.referentiel(etablissement, Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE)
                .parCode("FAUX_POSITIF").orElseThrow(), "Capteur mal posé", "inf.tremblay", t0.plusSeconds(180));
        alertes.enregistrer(relue);
        Map<String, String> fermee = transitionsDAlerte(alerte.identifiant());

        assertThat(generee).hasSize(1);
        assertThat(consultee).hasSize(2).containsAllEntriesOf(generee);
        assertThat(fermee).hasSize(4).containsAllEntriesOf(consultee);
        assertThat(alertes.parIdentifiant(contexte, alerte.identifiant()).orElseThrow().transitions())
                .extracting(TransitionAlerte::survenueA)
                .containsExactly(t0, t0.plusSeconds(60), t0.plusSeconds(120), t0.plusSeconds(180));
    }

    @Test
    @DisplayName("réenregistrer un épisode n'ajoute que ses nouvelles transitions; les anciennes restent intactes")
    void transitionsDEpisode() {
        EpisodeSuivi episode = EpisodeSuivi.activer(new OuvertureEpisode(new IdentifiantUsager(UUID.randomUUID()),
                etablissement, "MPOC-STD", 1, null), t0, "pilote");
        episodes.enregistrer(episode);
        Map<String, String> active = transitionsDEpisode(episode.identifiant());

        EpisodeSuivi relu = episodes.parIdentifiant(contexte, episode.identifiant()).orElseThrow();
        relu.suspendre("Vacances", "pilote", t0.plusSeconds(60));
        episodes.enregistrer(relu);
        Map<String, String> suspendu = transitionsDEpisode(episode.identifiant());
        relu.reactiver("pilote", t0.plusSeconds(120));
        relu.clore(EtatSuivi.TERMINE_COMME_PREVU, "Fin", "pilote", t0.plusSeconds(180));
        episodes.enregistrer(relu);
        episodes.enregistrer(relu);

        assertThat(active).hasSize(1);
        assertThat(suspendu).hasSize(2).containsAllEntriesOf(active);
        assertThat(transitionsDEpisode(episode.identifiant())).hasSize(4).containsAllEntriesOf(suspendu);
        assertThat(episodes.parIdentifiant(contexte, episode.identifiant()).orElseThrow().transitions())
                .extracting(TransitionSuivi::etat)
                .containsExactly(EtatSuivi.ACTIF, EtatSuivi.SUSPENDU, EtatSuivi.ACTIF, EtatSuivi.TERMINE_COMME_PREVU);
    }

    @Test
    @DisplayName("réenregistrer une synthèse laisse ses éléments intacts, revue comprise")
    void elementsDeSynthese() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        UUID identifiant = UUID.randomUUID();
        syntheses.enregistrer(synthese(usager, null, identifiant));
        String requete = """
                select o.identifiant::text, o.rang::text, o.xmin from synthese_observation o where o.synthese_id = ?
                union all select p.identifiant::text, p.rang::text, p.xmin from synthese_piste p where p.synthese_id = ?
                union all select r.identifiant::text, r.rang::text, r.xmin from synthese_recommandation r where r.synthese_id = ?
                union all select e.piste_id || '/' || e.rang, e.element::text, e.xmin from synthese_piste_element e
                    join synthese_piste p on p.identifiant = e.piste_id where p.synthese_id = ?
                """;
        Map<String, String> avant = lignes(requete, identifiant, identifiant, identifiant, identifiant);

        RevueProfessionnelle revue = new RevueProfessionnelle("inf.tremblay", RevueProfessionnelle.Statut.VALIDEE,
                null, t0.plusSeconds(60));
        syntheses.enregistrer(synthese(usager, revue, identifiant));
        Map<String, String> apres = lignes(requete, identifiant, identifiant, identifiant, identifiant);

        assertThat(avant).hasSize(5);
        assertThat(apres).isEqualTo(avant);
        SyntheseClinique relue = syntheses.parIdentifiant(contexte, identifiant).orElseThrow();
        assertThat(relue.revueEventuelle()).contains(revue);
        assertThat(relue.pistes().getFirst().elementsAVerifier()).containsExactly("Toux", "Expectorations");
        assertThat(relue.recommandations()).extracting(Recommandation::libelle).containsExactly("Appeler l'usager");
    }

    /** Une ligne dans chacune des six tables, pour cet usager. */
    private void peupler(IdentifiantUsager usager) {
        alertes.enregistrer(alerte(usager));
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(usager, etablissement, "MPOC-STD", 1, null),
                t0, "pilote"));
        syntheses.enregistrer(synthese(usager, null, UUID.randomUUID()));
    }

    private long compter(String table, IdentifiantUsager usager) {
        String parent = switch (table) {
            case "alerte_transition" -> "select count(*) from alerte_transition t join alerte a on a.id = t.alerte_id "
                    + "where a.usager_id = ?";
            case "episode_suivi_transition" -> "select count(*) from episode_suivi_transition t join episode_suivi e "
                    + "on e.id = t.episode_id where e.usager_id = ?";
            case "synthese_piste_element" -> "select count(*) from synthese_piste_element t join synthese_piste p "
                    + "on p.identifiant = t.piste_id join synthese_clinique s on s.identifiant = p.synthese_id "
                    + "where s.usager_id = ?";
            default -> "select count(*) from " + table + " t join synthese_clinique s on s.identifiant = t.synthese_id "
                    + "where s.usager_id = ?";
        };
        return jdbc.queryForObject(parent, Long.class, usager.valeur());
    }

    private static String cle(String table) {
        return switch (table) {
            case "alerte_transition" -> "alerte_id";
            case "episode_suivi_transition" -> "episode_id";
            case "synthese_piste_element" -> "piste_id";
            default -> "synthese_id";
        };
    }

    private String instructionPourUsager(IdentifiantUsager usager) {
        UUID instruction = UUID.randomUUID();
        Timestamp maintenant = Timestamp.from(Instant.now());
        jdbc.update("insert into instruction_destruction (identifiant, etablissement, portee, usager, donnee_par, "
                        + "recue_le, echeance, consignee_par, consignee_a) values (?, ?, 'USAGER', ?, 'Marie Côté', ?, ?, "
                        + "'exploitation', ?)", instruction, etablissement.code(), usager.valeur(),
                java.sql.Date.valueOf(LocalDate.now()), java.sql.Date.valueOf(LocalDate.now()), maintenant);
        return instruction.toString();
    }

    @Test
    @DisplayName("la base refuse toute modification, suppression ou troncature directe : chaque ligne est immuable")
    void baseRefuse() {
        peupler(new IdentifiantUsager(UUID.randomUUID()));

        for (String table : TABLES) {
            assertThatThrownBy(() -> annule("update " + table + " set " + cle(table) + " = " + cle(table)))
                    .as(table).hasMessageContaining("immuable").hasMessageContaining("ajout seul");
            assertThatThrownBy(() -> annule("delete from " + table)).as(table).hasMessageContaining("immuable");
            assertThatThrownBy(() -> annule("truncate " + table + " cascade")).as(table).hasMessageContaining("immuable");
        }
    }

    /* La base est partagée par tous les essais : une instruction qui passerait serait annulée. */
    private void annule(String instruction) {
        new TransactionTemplate(transactions).executeWithoutResult(etat -> {
            etat.setRollbackOnly();
            jdbc.execute(instruction);
        });
    }

    @Test
    @DisplayName("une instruction de destruction d'usager n'ouvre que les lignes de cet usager, et jamais le journal")
    void instructionDUsagerCirconscrite() {
        IdentifiantUsager vise = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantUsager autre = new IdentifiantUsager(UUID.randomUUID());
        peupler(vise);
        peupler(autre);
        String instruction = instructionPourUsager(vise);
        TransactionTemplate transaction = new TransactionTemplate(transactions);

        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class, instruction);
            jdbc.update("delete from alerte_transition where alerte_id in (select id from alerte where usager_id = ?)",
                    autre.valeur());
        })).as("un autre usager").hasMessageContaining("immuable");
        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class, instruction);
            jdbc.update("update alerte_transition set note = 'x' where alerte_id in (select id from alerte where usager_id = ?)",
                    vise.valeur());
        })).as("une modification n'est jamais admise").hasMessageContaining("immuable");
        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class, instruction);
            jdbc.update("insert into journal_utilisation (id, etablissement, auteur, acte, usager_id, survenu_a, duree_ms, "
                    + "reussi) values (?, ?, 'essai', 'CONSULTER_DOSSIER', ?, ?, 1, true)", UUID.randomUUID(),
                    etablissement.code(), vise.valeur(), Timestamp.from(Instant.now()));
            jdbc.update("delete from journal_utilisation where usager_id = ?", vise.valeur());
        })).as("le journal ne cède qu'à la fin du contrat").hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from alerte_transition where alerte_id in "
                + "(select id from alerte where usager_id = ?)", vise.valeur()))
                .as("sans annonce").hasMessageContaining("immuable");

        transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class, instruction);
            jdbc.update("delete from synthese_piste_element where piste_id in (select p.identifiant from synthese_piste p "
                    + "join synthese_clinique s on s.identifiant = p.synthese_id where s.usager_id = ?)", vise.valeur());
            jdbc.update("delete from alerte_transition where alerte_id in (select id from alerte where usager_id = ?)",
                    vise.valeur());
        });
        assertThat(compter("synthese_piste_element", vise)).isZero();
        assertThat(compter("alerte_transition", vise)).isZero();
        for (String table : TABLES) {
            assertThat(compter(table, autre)).as(table).isPositive();
        }
    }
}
