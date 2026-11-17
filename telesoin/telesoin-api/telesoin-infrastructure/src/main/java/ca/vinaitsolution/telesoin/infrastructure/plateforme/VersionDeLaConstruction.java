package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.SourceDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.Optional;
import java.util.Properties;

/**
 * FONC-S12 — la version servie est celle que la construction a écrite, jamais une constante du code.
 *
 * <p>Deux fichiers, produits par Maven : {@code META-INF/build-info.properties} (version et instant,
 * par le greffon Spring Boot) et {@code git.properties} (commit, par git-commit-id). Lus une fois :
 * ils ne changent pas tant que le processus vit.
 *
 * <p><strong>Sans build-info, le démarrage échoue.</strong> Servir « version inconnue » laisserait
 * l'écran « Nouveautés » affirmer quelque chose qu'aucune construction n'a dit. Le commit, lui, peut
 * manquer : l'image Docker se construit sans le répertoire {@code .git}, et il est alors dit inconnu.
 */
public class VersionDeLaConstruction implements SourceDeLaVersion {

    /** Emplacements par défaut, ceux qu'écrivent les greffons Maven de telesoin-bootstrap. */
    public static final String BUILD_INFO = "/META-INF/build-info.properties";
    public static final String GIT = "/git.properties";

    private final VersionDeLApplication version;

    /** @throws IOException fichier présent mais illisible : le démarrage doit échouer. */
    public VersionDeLaConstruction(String cheminBuildInfo, String cheminGit) throws IOException {
        Properties construction = lire(cheminBuildInfo)
                .orElseThrow(() -> new IllegalStateException("Informations de construction introuvables : "
                        + cheminBuildInfo + " (greffon spring-boot-maven-plugin, but build-info)."));
        Properties git = lire(cheminGit).orElseGet(Properties::new);
        this.version = new VersionDeLApplication(construction.getProperty("build.version"),
                Optional.ofNullable(git.getProperty("git.commit.id.abbrev")),
                Optional.ofNullable(construction.getProperty("build.time")).map(Instant::parse));
    }

    @Override
    public VersionDeLApplication versionServie() {
        return version;
    }

    private static Optional<Properties> lire(String chemin) throws IOException {
        try (InputStream flux = VersionDeLaConstruction.class.getResourceAsStream(chemin)) {
            if (flux == null) {
                return Optional.empty();
            }
            Properties proprietes = new Properties();
            proprietes.load(flux);
            return Optional.of(proprietes);
        }
    }
}
