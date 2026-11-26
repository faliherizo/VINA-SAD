package ca.vinaitsolution.telesoin.persistance;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.ExecConfig;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** Le script livré qui crée le compte d'exécution (ADR-0114), joué dans le conteneur de la base d'essai. */
public final class CompteDExecutionDEssai {

    public static final String COMPTE = "telesoin_execution";
    public static final String MOT_DE_PASSE = "execution-d-essai";
    private static final String SCRIPT = "/tmp/compte-d-execution.sh";

    private CompteDExecutionDEssai() {
    }

    /** Crée le compte, ou échoue en rendant la sortie du script. */
    public static void creer(PostgreSQLContainer<?> base) throws IOException, InterruptedException {
        ExecResult resultat = jouer(base, COMPTE, MOT_DE_PASSE);
        if (resultat.getExitCode() != 0) {
            throw new IllegalStateException("compte d'exécution non créé : " + resultat.getStderr());
        }
    }

    public static ExecResult jouer(PostgreSQLContainer<?> base, String compte, String motDePasse)
            throws IOException, InterruptedException {
        return jouer(base, new Proprietaire(base.getUsername(), base.getDatabaseName(), base.getPassword()), compte,
                motDePasse);
    }

    /** Le propriétaire du schéma sous lequel le script se joue, quand il n'est pas le compte du conteneur. */
    public record Proprietaire(String compte, String base, String motDePasse) {
    }

    public static ExecResult jouer(PostgreSQLContainer<?> base, Proprietaire proprietaire, String compte,
                                   String motDePasse) throws IOException, InterruptedException {
        base.copyFileToContainer(
                MountableFile.forHostPath("../../outils/sauvegarde/base/compte-d-execution.sh", 0755), SCRIPT);
        return base.execInContainer(ExecConfig.builder().user("postgres").command(new String[] {"sh", "-c",
            String.join(" ", List.of("TELESOIN_BD_UTILISATEUR=" + proprietaire.compte(),
                "TELESOIN_BD_NOM=" + proprietaire.base(), "TELESOIN_BD_MOTDEPASSE=" + proprietaire.motDePasse(),
                "TELESOIN_BD_EXECUTION_UTILISATEUR=" + compte,
                "TELESOIN_BD_EXECUTION_MOTDEPASSE=" + motDePasse, SCRIPT))}).build());
    }

    public static Connection connexion(PostgreSQLContainer<?> base) throws SQLException {
        return DriverManager.getConnection(base.getJdbcUrl(), COMPTE, MOT_DE_PASSE);
    }
}
