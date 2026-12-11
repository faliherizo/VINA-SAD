package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContexteSessionPostgres;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContratDuCloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.SourceDeDonneesCloisonnee;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Le contrat d'isolation commun (ADR-0090, ADR-0223), joué sur PostgreSQL réel par la configuration de l'application :
 * même source de données, même cloisonnement que ceux qu'elle sert. La table d'essai est cloisonnée par
 * {@code telesoin_cloisonner} (Liquibase 130), comme toute table de l'application.
 */
@DisplayName("Cloisonnement par la sécurité au niveau des lignes de PostgreSQL, contrat commun")
class CloisonnementSurPostgresTest extends SurPostgresReel implements ContratDuCloisonnementDeLaBase {

    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private DataSource source;

    @Override
    public CloisonnementDeLaBase cloisonnement() {
        return cloisonnement;
    }

    @Override
    public DataSource sourceDeLApplication() {
        return source;
    }

    @Override
    public String contournementLibre() {
        return "select set_config('telesoin.etablissement', '', false), set_config('telesoin.contournement', ?, false)";
    }

    @BeforeEach
    void tableDEssaiCloisonnee() {
        cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> {
            new JdbcTemplate(source).execute("""
                    create schema if not exists essai_cloisonnement;
                    create table if not exists essai_cloisonnement.element (id varchar(40) primary key,
                        etablissement varchar(32), libelle varchar(200) not null);
                    select telesoin_cloisonner('essai_cloisonnement.element');
                    grant usage on schema essai_cloisonnement to telesoin_application;
                    grant select, insert, update, delete on essai_cloisonnement.element to telesoin_application;
                    """);
            return null;
        });
    }

    @Test
    @DisplayName("l'application, sans réglage, pose la portée par le contexte de session de PostgreSQL")
    void contexteDePostgres() {
        assertThat(source).isInstanceOf(SourceDeDonneesCloisonnee.class);
        String role = cloisonnement.restreindreA(new ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement(
                "C-ROLE"), () -> new JdbcTemplate(source).queryForObject("select current_user", String.class));

        assertThat(role).isEqualTo("telesoin_application");
        assertThat(new ContexteSessionPostgres("telesoin_application").sgbd().nomDuProduit()).isEqualTo("PostgreSQL");
    }
}
