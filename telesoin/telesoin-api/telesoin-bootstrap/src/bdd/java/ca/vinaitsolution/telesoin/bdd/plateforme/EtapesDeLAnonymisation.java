package ca.vinaitsolution.telesoin.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Étapes de « L'anonymisation refuse une liste de champs fautive » (US-475, CE-04 et CE-05). Le script est lancé sur
 * la base partagée des essais : seuls les refus y sont joués, qui n'écrivent rien.
 */
public class EtapesDeLAnonymisation {

    private static final String SCRIPTS = "/tmp/anonymisation-bdd";

    private final JdbcTemplate jdbc;
    private long anonymesAvant;
    private ExecResult resultat;

    public EtapesDeLAnonymisation(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Etantdonné("la liste livrée des champs identifiants, augmentée de {string}")
    public void liste(String ligne) throws Exception {
        PostgreSQLContainer<?> base = SurPostgresReel.conteneur();
        base.copyFileToContainer(MountableFile.forHostPath("../../outils/anonymisation"), SCRIPTS);
        base.execInContainer("sh", "-c", "cp " + SCRIPTS + "/champs-identifiants.conf /tmp/liste-bdd.conf && echo '"
                + ligne + "' >> /tmp/liste-bdd.conf");
        anonymesAvant = anonymes();
    }

    @Quand("l'anonymisation est lancée sur la base nommée")
    public void lancer() throws Exception {
        PostgreSQLContainer<?> base = SurPostgresReel.conteneur();
        resultat = base.execInContainer("sh", "-c", "PGUSER=" + base.getUsername() + " PGDATABASE="
                + base.getDatabaseName() + " TELESOIN_ANONYMISATION_BASE=" + base.getDatabaseName() + " sh " + SCRIPTS
                + "/anonymiser.sh /tmp/liste-bdd.conf");
    }

    @Alors("elle échoue en disant {string}")
    public void echoue(String motif) {
        assertThat(resultat.getExitCode()).isNotZero();
        assertThat(resultat.getStdout() + resultat.getStderr()).contains(motif);
    }

    @Alors("aucun usager n'a été anonymisé")
    public void rienNAChange() {
        assertThat(anonymes()).isEqualTo(anonymesAvant);
    }

    private long anonymes() {
        return jdbc.queryForObject("select count(*) from usager where nom like 'Anonyme-%'", Long.class);
    }
}
