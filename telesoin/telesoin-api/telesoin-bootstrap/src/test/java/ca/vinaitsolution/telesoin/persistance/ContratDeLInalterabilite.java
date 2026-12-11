package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Contrat des tables « en ajout seul » (FONC-S02, Devis 16.10; ADR-0013, ADR-0227; US-609-f), joué sur PostgreSQL et
 * sur SQL Server réels, sur une table qui existe dans les deux journaux : le registre des clés (104 / 291), écrit par
 * son adaptateur porté.
 *
 * <p>Une ligne s'ajoute et se relit; elle ne se modifie, ne se supprime ni ne se tronque — ni par l'application, ni
 * par le propriétaire du schéma — et la base dit pourquoi. Sur PostgreSQL, ce sont les déclencheurs de la 104; sur
 * SQL Server, ceux que pose {@code telesoin_inalterabilite.mettre_en_ajout_seul} (290).
 */
public interface ContratDeLInalterabilite {

    /** L'adaptateur porté du registre, sur la source de l'application. */
    RegistreDesCles registreDesCles();

    /** L'adaptateur porté du registre des incidents (140 / 291), table de la plateforme sans établissement. */
    JournalDesSignauxDAlerte journalDesSignaux();

    CloisonnementDeLaBase cloisonnement();

    /** La connexion de l'application, sous son rôle et cloisonnée. */
    JdbcTemplate application();

    DialecteSql dialecte();

    /**
     * Exécute une instruction sous le propriétaire du schéma, dans la portée de cet établissement : sur SQL Server, la
     * Security Policy le vise lui aussi, et sans portée il ne toucherait aucune ligne.
     */
    void commeProprietaire(IdentifiantEtablissement etablissement, String sql, Object... parametres);

    private EvenementDeCle consigne(IdentifiantEtablissement etablissement) {
        EvenementDeCle evenement = new EvenementDeCle(UUID.randomUUID(), etablissement, NatureDEvenementDeCle.GENEREE,
                "cle-essai/1", "essai.inalterabilite", Instant.now().truncatedTo(ChronoUnit.MICROS),
                "Contrat de l'inaltérabilité");
        cloisonnement().restreindreA(etablissement, () -> {
            registreDesCles().consigner(evenement);
            return null;
        });
        return evenement;
    }

    private static IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("INAL-" + UUID.randomUUID().toString().substring(0, 8));
    }

    private String motif(IdentifiantEtablissement etablissement, UUID evenement) {
        return cloisonnement().restreindreA(etablissement, () -> application().queryForObject(
                "select motif from registre_des_cles where identifiant = ?", String.class,
                dialecte().versBase(evenement)));
    }

    @Test
    @DisplayName("contrat : une ligne s'ajoute et se relit par l'adaptateur porté")
    default void ajouteEtRelit() {
        IdentifiantEtablissement ici = etablissement();
        EvenementDeCle evenement = consigne(ici);

        assertThat(cloisonnement().restreindreA(ici, () -> registreDesCles().historique(ici)))
                .containsExactly(evenement);
    }

    @Test
    @DisplayName("contrat : l'application ne modifie ni ne supprime une ligne; la base nomme le registre et le geste")
    default void lApplicationNeModifiePas() {
        IdentifiantEtablissement ici = etablissement();
        EvenementDeCle evenement = consigne(ici);
        Object identifiant = dialecte().versBase(evenement.identifiant());

        assertThatThrownBy(() -> cloisonnement().restreindreA(ici, () -> application().update(
                "update registre_des_cles set motif = 'réécrit' where identifiant = ?", identifiant)))
                .isInstanceOf(DataAccessException.class).hasStackTraceContaining("ajout seul")
                .hasStackTraceContaining("UPDATE");
        assertThatThrownBy(() -> cloisonnement().restreindreA(ici, () -> application().update(
                "delete from registre_des_cles where identifiant = ?", identifiant)))
                .isInstanceOf(DataAccessException.class).hasStackTraceContaining("ajout seul")
                .hasStackTraceContaining("DELETE");
        assertThat(motif(ici, evenement.identifiant())).isEqualTo(evenement.motif());
    }

    @Test
    @DisplayName("contrat : le propriétaire du schéma lui-même ne modifie, ne supprime ni ne tronque")
    default void leProprietaireNonPlus() {
        IdentifiantEtablissement ici = etablissement();
        EvenementDeCle evenement = consigne(ici);
        Object identifiant = dialecte().versBase(evenement.identifiant());

        assertThatThrownBy(() -> commeProprietaire(ici, "update registre_des_cles set motif = 'réécrit' "
                + "where identifiant = ?", identifiant)).hasStackTraceContaining("ajout seul");
        assertThatThrownBy(() -> commeProprietaire(ici, "delete from registre_des_cles where identifiant = ?",
                identifiant)).hasStackTraceContaining("ajout seul");
        assertThatThrownBy(() -> commeProprietaire(ici, "truncate table registre_des_cles"))
                .isInstanceOf(Exception.class);
        assertThat(motif(ici, evenement.identifiant())).isEqualTo(evenement.motif());
    }

    @Test
    @DisplayName("contrat : l'application ne tronque pas la table")
    default void lApplicationNeTronquePas() {
        IdentifiantEtablissement ici = etablissement();
        EvenementDeCle evenement = consigne(ici);

        assertThatThrownBy(() -> cloisonnement().restreindreA(ici, () -> {
            application().execute("truncate table registre_des_cles");
            return null;
        })).isInstanceOf(DataAccessException.class);
        assertThat(motif(ici, evenement.identifiant())).isEqualTo(evenement.motif());
    }

    @Test
    @DisplayName("contrat : une modification qui ne touche aucune ligne n'est pas un refus")
    default void aucuneLigneTouchee() {
        IdentifiantEtablissement ici = etablissement();

        assertThat(cloisonnement().restreindreA(ici, () -> application().update(
                "update registre_des_cles set motif = 'rien' where identifiant = ?",
                dialecte().versBase(UUID.randomUUID())))).isZero();
    }

    @Test
    @DisplayName("contrat : le registre des incidents, sans établissement, est en ajout seul lui aussi")
    default void registreDesIncidents() {
        String empreinte = UUID.randomUUID().toString().replace("-", "");
        SignalDAlerte signal = new SignalDAlerte(new EmpreinteDAlerte(empreinte), "EssaiInalterabilite",
                GraviteDIncident.P3, EtatDuSignal.DECLENCHE, "Contrat de l'inaltérabilité",
                Instant.parse("2026-12-11T10:00:00Z"), Optional.empty(), Instant.parse("2026-12-11T10:00:05Z"));
        IdentifiantEtablissement aucun = etablissement();

        assertThat(cloisonnement().restreindreA(aucun, () -> journalDesSignaux().consigner(signal))).isTrue();
        assertThat(cloisonnement().restreindreA(aucun, () -> journalDesSignaux().consigner(signal))).isFalse();
        assertThatThrownBy(() -> cloisonnement().restreindreA(aucun, () -> application().update(
                "update signal_d_alerte set resume = 'réécrit' where empreinte = ?", empreinte)))
                .isInstanceOf(DataAccessException.class).hasStackTraceContaining("ajout seul");
        assertThatThrownBy(() -> cloisonnement().restreindreA(aucun, () -> application().update(
                "delete from signal_d_alerte where empreinte = ?", empreinte)))
                .isInstanceOf(DataAccessException.class).hasStackTraceContaining("ajout seul");
        assertThat(cloisonnement().restreindreA(aucun, () -> application().queryForObject(
                "select resume from signal_d_alerte where empreinte = ?", String.class, empreinte)))
                .isEqualTo("Contrat de l'inaltérabilité");
    }
}
