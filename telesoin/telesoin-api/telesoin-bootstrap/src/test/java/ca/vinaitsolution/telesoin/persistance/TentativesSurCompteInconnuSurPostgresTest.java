package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.infrastructure.journal.RegistreDesTentativesInconnues;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/** Devis 18.13 (US-474) : tentatives sur un compte inconnu, au registre d'exploitation, sur PostgreSQL. */
@DisplayName("Tentatives sur compte inconnu au registre d'exploitation (Devis 18.13, US-474)")
class TentativesSurCompteInconnuSurPostgresTest extends SurPostgresReel {

    @Autowired private OuvrirUneSession ouvrir;
    @Autowired private RegistreDesTentativesInconnues registre;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("une connexion sur un identifiant inconnu est consignée par son empreinte, sans établissement ni clair")
    void consignee() {
        String identifiant = "personne." + UUID.randomUUID() + "@exemple.invalid";
        long avant = jdbc.queryForObject("select count(*) from journal_utilisation", Long.class);

        assertThatThrownBy(() -> ouvrir.executer(new OuvrirUneSession.Identifiants(identifiant, "mauvais-mot-de-passe")))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> ouvrir.executer(new OuvrirUneSession.Identifiants(" " + identifiant.toUpperCase() + " ",
                "autre"))).isInstanceOf(RuntimeException.class);

        List<String> empreintes = jdbc.queryForList("select empreinte from tentative_sur_compte_inconnu "
                + "where survenue_a > now() - interval '1 day' order by survenue_a desc limit 2", String.class);
        assertThat(empreintes).hasSize(2).allMatch(empreinte -> empreinte.matches("[0-9a-f]{64}"));
        assertThat(empreintes.get(0)).as("même identifiant, même empreinte").isEqualTo(empreintes.get(1));
        assertThat(jdbc.queryForObject("select count(*) from tentative_sur_compte_inconnu where empreinte like ? "
                + "or voie like ?", Long.class, "%personne%", "%personne%")).isZero();
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation", Long.class))
                .as("aucun établissement n'est imputé").isEqualTo(avant);
        assertThat(jdbc.queryForObject("select count(*) from information_schema.columns where table_name = "
                + "'tentative_sur_compte_inconnu' and column_name = 'etablissement'", Long.class)).isZero();
    }

    @Test
    @DisplayName("le registre est en ajout seul : ni modification, ni suppression récente, ni troncature, ni changement de clé")
    void ajoutSeul() {
        registre.consigner("quelqu.un", "mot-de-passe", Instant.now());

        assertThatThrownBy(() -> jdbc.update("update tentative_sur_compte_inconnu set voie = 'x'"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from tentative_sur_compte_inconnu"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.execute("truncate tentative_sur_compte_inconnu"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("update cle_des_tentatives set cle = 'aa'"))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("select count(*) from cle_des_tentatives", Long.class)).isOne();
    }

    @Test
    @DisplayName("une tentative de plus de 13 mois peut être épurée")
    void epurationApres13Mois() {
        UUID ancienne = UUID.randomUUID();
        jdbc.update("insert into tentative_sur_compte_inconnu (identifiant, survenue_a, empreinte, voie) "
                + "values (?, now() - interval '14 months', ?, 'mot-de-passe')", ancienne, "0".repeat(64));

        assertThat(jdbc.update("delete from tentative_sur_compte_inconnu where identifiant = ?", ancienne)).isOne();
    }

    @Autowired private ca.vinaitsolution.telesoin.application.identite.ConsulterLesTentativesSurCompteInconnu consulter;

    @Test
    @DisplayName("US-508 : l'exploitation lit le registre; la lecture, refus compris, est journalisée; l'index de la période existe")
    void lectureJournalisee() {
        String identifiant = "lecture." + UUID.randomUUID() + "@exemple.invalid";
        registre.consigner(identifiant, "mot-de-passe", Instant.now());
        registre.consigner(identifiant, "mot-de-passe", Instant.now());
        var ici = ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement.capitaleNationale();
        var exploitation = new ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation("exploitant.us508",
                ici, java.util.Set.of(), java.util.Set.of(ca.vinaitsolution.telesoin.domain.partage.Role
                .ROLE_TS_SUPER_ADMIN));
        var pilote = new ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation("pilote.us508", ici,
                java.util.Set.of(), java.util.Set.of(ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PILOTAGE));

        var vue = consulter.pendant(exploitation, null, null,
                ca.vinaitsolution.telesoin.domain.partage.Pagination.premiere());
        assertThatThrownBy(() -> consulter.pendant(pilote, null, null,
                ca.vinaitsolution.telesoin.domain.partage.Pagination.premiere()))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.AccesRefuse.class);

        assertThat(vue.total()).isGreaterThanOrEqualTo(2);
        assertThat(vue.tentatives().getFirst().repetitions()).isGreaterThanOrEqualTo(2);
        assertThat(vue.tentatives()).noneMatch(tentative -> tentative.empreinte().contains("lecture"));
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and auteur = ? and reussi", Long.class, ici.code(),
                "CONSULTER_LES_TENTATIVES_SUR_COMPTE_INCONNU", "exploitant.us508")).isOne();
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and auteur = ? and not reussi", Long.class, ici.code(),
                "CONSULTER_LES_TENTATIVES_SUR_COMPTE_INCONNU", "pilote.us508")).isOne();
        assertThat(jdbc.queryForObject("select count(*) from pg_indexes where indexname = "
                + "'ix_tentative_sur_compte_inconnu_survenue'", Long.class)).isOne();
    }
}
