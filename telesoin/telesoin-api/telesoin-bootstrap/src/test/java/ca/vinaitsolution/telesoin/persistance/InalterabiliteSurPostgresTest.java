package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Le contrat des tables en ajout seul, sur PostgreSQL : les déclencheurs des 104 et 140, inchangés (US-609-f,
 * ADR-0227). Le propriétaire du schéma, que la sécurité au niveau des lignes ne vise pas (130), se connecte ici sous
 * le compte du conteneur.
 */
@DisplayName("Tables en ajout seul, sur PostgreSQL (registres des clés et des incidents)")
class InalterabiliteSurPostgresTest extends SurPostgresReel implements ContratDeLInalterabilite {

    @Autowired private RegistreDesCles registreDesCles;
    @Autowired private JournalDesSignauxDAlerte journalDesSignaux;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DialecteSql dialecte;

    @Override
    public RegistreDesCles registreDesCles() {
        return registreDesCles;
    }

    @Override
    public JournalDesSignauxDAlerte journalDesSignaux() {
        return journalDesSignaux;
    }

    @Override
    public CloisonnementDeLaBase cloisonnement() {
        return cloisonnement;
    }

    @Override
    public JdbcTemplate application() {
        return jdbc;
    }

    @Override
    public DialecteSql dialecte() {
        return dialecte;
    }

    @Override
    public void commeProprietaire(IdentifiantEtablissement etablissement, String sql, Object... parametres) {
        new JdbcTemplate(new DriverManagerDataSource(conteneur().getJdbcUrl(), conteneur().getUsername(),
                conteneur().getPassword())).update(sql, parametres);
    }
}
