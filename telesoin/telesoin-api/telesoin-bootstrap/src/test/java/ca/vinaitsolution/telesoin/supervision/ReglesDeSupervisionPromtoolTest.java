package ca.vinaitsolution.telesoin.supervision;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/**
 * ADR-0100 — la configuration du bac à sable de supervision ({@code telesoin/outils/supervision}) vérifiée par les
 * outils mêmes de Prometheus et d'Alertmanager, dans leurs images : {@code promtool check rules}, {@code promtool
 * test rules} (chaque alerte éprouvée sur des séries de la forme publiée par l'API), {@code promtool check config} et
 * {@code amtool check-config}. Une règle mal écrite ou une alerte qui ne se déclenche plus fait échouer la
 * construction, et non l'astreinte un soir de panne.
 */
@EssaiDIntegration
@EnabledIf("dockerDisponible")
@DisplayName("Règles et routage de la supervision vérifiés par promtool et amtool (ADR-0100)")
class ReglesDeSupervisionPromtoolTest {

    private static final Path SUPERVISION = Path.of("../../outils/supervision").toAbsolutePath().normalize();

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    private static GenericContainer<?> outil(String image) {
        return new GenericContainer<>(DockerImageName.parse(image))
                .withCreateContainerCmdModifier(commande -> commande.withEntrypoint("/bin/sh").withUser("root"))
                .withCommand("-c", "sleep 300")
                .withCopyFileToContainer(MountableFile.forHostPath(SUPERVISION), "/supervision");
    }

    private static void reussir(GenericContainer<?> conteneur, String... commande) throws Exception {
        ExecResult resultat = conteneur.execInContainer(commande);
        assertThat(resultat.getExitCode()).as(String.join(" ", commande) + "\n" + resultat.getStdout()
                + resultat.getStderr()).isZero();
    }

    @Test
    @DisplayName("promtool : règles valides, chaque alerte éprouvée, configuration du collecteur valide")
    void promtool() throws Exception {
        assertThat(Files.exists(SUPERVISION.resolve("essais-regles.yml"))).isTrue();
        try (GenericContainer<?> prometheus = outil("prom/prometheus:v3.5.0")) {
            prometheus.start();
            reussir(prometheus, "/bin/promtool", "check", "rules", "/supervision/regles-prometheus.yml");
            reussir(prometheus, "/bin/sh", "-c", "cd /supervision && /bin/promtool test rules essais-regles.yml");
            reussir(prometheus, "/bin/sh", "-c", "mkdir -p /etc/prometheus /run/secrets"
                    + " && cp /supervision/regles-prometheus.yml /etc/prometheus/"
                    + " && echo jeton > /run/secrets/telesoin_supervision_jeton"
                    + " && /bin/promtool check config /supervision/prometheus.yml");
        }
    }

    @Test
    @DisplayName("amtool : le routage vers le récepteur de Télésoin est valide")
    void amtool() throws Exception {
        try (GenericContainer<?> alertmanager = outil("prom/alertmanager:v0.28.1")) {
            alertmanager.start();
            reussir(alertmanager, "/bin/sh", "-c", "mkdir -p /run/secrets"
                    + " && echo jeton > /run/secrets/telesoin_alertmanager_jeton"
                    + " && /bin/amtool check-config /supervision/alertmanager.yml");
        }
    }
}
