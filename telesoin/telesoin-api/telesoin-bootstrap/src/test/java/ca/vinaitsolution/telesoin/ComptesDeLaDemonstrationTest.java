package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La démonstration ouvre chaque profil : un rôle sans compte de démonstration laisse ses écrans indémontrables — c'est
 * ce qui était arrivé au portail partenaire, dont aucun compte ne portait le rôle jusqu'à la migration 246.
 */
@DisplayName("Comptes de démonstration : un par rôle de la plateforme")
class ComptesDeLaDemonstrationTest {

    /** Les migrations qui sèment des comptes de démonstration (contexte « demo »). */
    private static final List<String> MIGRATIONS = List.of("022-comptes-de-demonstration.sql",
            "028-registre-des-etablissements.sql", "246-compte-partenaire-de-demonstration.sql");

    private static final Pattern ROLE_ACCORDE = Pattern.compile(
            "insert into compte_role \\(compte, role\\)\\s+select '[a-z.]+', '(ROLE_TS_[A-Z_]+)'");

    @Test
    @DisplayName("chaque rôle est accordé à au moins un compte de démonstration")
    void chaqueRole() throws IOException {
        Set<String> accordes = new TreeSet<>();
        for (String migration : MIGRATIONS) {
            Matcher accorde = ROLE_ACCORDE.matcher(lire(migration));
            while (accorde.find()) {
                accordes.add(accorde.group(1));
            }
        }

        Set<String> roles = Arrays.stream(Role.values()).map(Enum::name).collect(Collectors.toCollection(TreeSet::new));
        assertThat(accordes).isEqualTo(roles);
    }

    @Test
    @DisplayName("le compte du portail partenaire n'est semé qu'en démonstration, avec son propre sel")
    void comptePartenaire() throws IOException {
        String migration = lire("246-compte-partenaire-de-demonstration.sql");
        String comptes = lire("022-comptes-de-demonstration.sql");
        Matcher empreinte = Pattern.compile("'(\\$2a\\$12\\$[./A-Za-z0-9]{53})'").matcher(migration);

        assertThat(migration).contains("contextFilter:demo").contains("'partenaire.demonstration', 'ROLE_TS_PARTENAIRE'");
        assertThat(empreinte.find()).isTrue();
        assertThat(comptes).doesNotContain(empreinte.group(1));
    }

    private String lire(String migration) throws IOException {
        try (InputStream flux = getClass().getResourceAsStream("/db/changelog/" + migration)) {
            assertThat(flux).as(migration).isNotNull();
            return new String(flux.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
