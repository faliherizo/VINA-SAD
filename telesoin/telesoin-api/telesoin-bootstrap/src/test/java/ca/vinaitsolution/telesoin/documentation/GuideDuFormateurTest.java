package ca.vinaitsolution.telesoin.documentation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.documentation.RattachementDAide;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * FONC-S10 (Contrat 0.01.08 a) — le guide du formateur est tiré du mode d'emploi livré, et le
 * fichier versionné en est la copie exacte.
 *
 * <p>Le contrat demande une documentation qui permette au technicien de l'organisme de
 * <em>former</em> les utilisateurs. Rédigée à part, elle aurait dérivé du mode d'emploi au premier
 * écran modifié — deux textes, dont un seul aurait été tenu à jour. Elle est donc produite ici, à
 * partir des mêmes fichiers et du même plan de navigation, et l'essai échoue dès que le fichier
 * versionné ne correspond plus.
 *
 * <p>Pour régénérer après une modification du mode d'emploi ou de la navigation :
 * {@code mvn -o install -Djacoco.skip=true -Dtest=GuideDuFormateurTest
 * -Dsurefire.failIfNoSpecifiedTests=false -Dguide-du-formateur.regenerer=true}, depuis
 * {@code telesoin-api}.
 */
@DisplayName("FONC-S10 — guide du formateur tiré du mode d'emploi")
class GuideDuFormateurTest {

    private static final Path FICHIER = Path.of("docs", "documentation-utilisateur",
            "guide-du-formateur.md");

    /**
     * Libellés des rôles : ceux de l'écran des comptes (fonctionnalites/administration) pour les
     * rôles qu'une administration accorde, et les métiers du domicile et de l'exploitation.
     */
    private static final Map<Role, String> ROLES = new EnumMap<>(Map.ofEntries(
            Map.entry(Role.ROLE_TS_INTERVENANT, "Intervenant clinique"),
            Map.entry(Role.ROLE_TS_INSCRIPTION, "Inscription au suivi"),
            Map.entry(Role.ROLE_TS_PILOTAGE, "Pilotage clinique"),
            Map.entry(Role.ROLE_TS_PARC, "Gestion du parc"),
            Map.entry(Role.ROLE_TS_EXTRACTION, "Extraction des données"),
            Map.entry(Role.ROLE_TS_MILIEU_VIE, "Personnel de milieu de vie"),
            Map.entry(Role.ROLE_TS_PARTENAIRE, "Partenaire du réseau"),
            Map.entry(Role.ROLE_TS_ADMINISTRATION, "Administration des comptes"),
            Map.entry(Role.ROLE_TS_USAGER, "Personne suivie"),
            Map.entry(Role.ROLE_TS_PROCHE, "Proche aidant"),
            Map.entry(Role.ROLE_TS_SUPER_ADMIN, "Exploitation de la plateforme")));

    @Test
    @DisplayName("chaque rôle a son libellé")
    void chaqueRoleASonLibelle() {
        assertThat(ROLES.keySet()).containsExactlyInAnyOrder(Role.values());
    }

    @Test
    @DisplayName("le fichier versionné est la copie exacte du guide tiré du mode d'emploi")
    void fichierAJour() throws Exception {
        String attendu = rediger(ModeDEmploiLivre.charger());
        Path fichier = racineDuDepot().resolve(FICHIER);
        if (Boolean.getBoolean("guide-du-formateur.regenerer")) {
            Files.createDirectories(fichier.getParent());
            Files.writeString(fichier, attendu, StandardCharsets.UTF_8);
        }

        assertThat(Files.exists(fichier)).as("%s absent : régénérez-le", FICHIER).isTrue();
        assertThat(Files.readString(fichier, StandardCharsets.UTF_8))
                .as("%s ne correspond plus au mode d'emploi : régénérez-le (voir la "
                        + "documentation de GuideDuFormateurTest)", FICHIER)
                .isEqualTo(attendu);
    }

    private static Path racineDuDepot() {
        Path courant = Path.of("").toAbsolutePath();
        while (courant != null && !Files.isDirectory(courant.resolve("docs/XX977349-261102"))) {
            courant = courant.getParent();
        }
        assertThat(courant).as("racine du dépôt introuvable").isNotNull();
        return courant;
    }

    static String rediger(ModeDEmploiLivre livre) throws IOException {
        Properties libelles = libelles();
        StringBuilder guide = new StringBuilder(ENTETE);
        for (CleDeModule module : modulesDansLOrdre(livre)) {
            List<ArticleDAide> articles = livre.articles.stream()
                    .filter(article -> article.rattachement().module().equals(module))
                    .toList();
            if (articles.isEmpty()) {
                continue;
            }
            guide.append("\n## ")
                    .append(libelles.getProperty("module." + module.valeur() + ".libelle"))
                    .append(" (module `").append(module.valeur()).append("`)\n");
            for (ArticleDAide article : articles) {
                guide.append(article(article, livre.ecrans()));
            }
        }
        return guide.toString();
    }

    /** L'ordre du plan de navigation, puis les modules sans écran. */
    private static Set<CleDeModule> modulesDansLOrdre(ModeDEmploiLivre livre) {
        Set<CleDeModule> ordre = new LinkedHashSet<>();
        livre.ecrans().forEach(ecran -> ordre.add(ecran.module()));
        livre.catalogue.modules().stream().map(DescripteurDeModule::cle).sorted()
                .forEach(ordre::add);
        return ordre;
    }

    private static String article(ArticleDAide article, List<EcranDeNavigation> ecrans) {
        SectionDAide section = article.section();
        RattachementDAide rattachement = article.rattachement();
        StringBuilder texte = new StringBuilder("\n### ");
        if (rattachement.porteSurUnEcran()) {
            texte.append("Écran « ").append(section.titre()).append(" » — ")
                    .append(rattachement.surface() == Surface.WEB ? "web, `" : "mobile, onglet `")
                    .append(rattachement.ecran()).append("`\n\n")
                    .append("- **Ouvert à** : ").append(ouvertA(rattachement, ecrans, section)).append('\n');
        } else if (section.roles().isEmpty()) {
            texte.append("Dépannage : ").append(section.titre()).append("\n\n");
        } else {
            texte.append("Parcours : ").append(section.titre()).append("\n\n")
                    .append("- **Pour** : ").append(section.pourQui()).append('\n');
        }
        if (section.roles().isEmpty() && !rattachement.porteSurUnEcran()) {
            return texte.append(section.contenu()).append('\n').toString();
        }
        section.contenu().lines().forEach(ligne -> texte.append(etape(ligne)));
        return texte.toString();
    }

    /**
     * Les rôles qui ouvrent l'écran, lus au plan de navigation; pour un écran hors du plan — l'accueil, ouvert à toute
     * personne connectée et composé selon son rôle (US-573) —, le public que nomme sa section d'aide.
     */
    private static String ouvertA(RattachementDAide rattachement, List<EcranDeNavigation> ecrans, SectionDAide section) {
        String roles = ecrans.stream()
                .filter(rattachement::designe)
                .flatMap(ecran -> ecran.roles().stream())
                .sorted()
                .map(ROLES::get)
                .collect(Collectors.joining(", "));
        return roles.isEmpty() ? section.pourQui() : roles;
    }

    private static String etape(String ligne) {
        int separateur = ligne.indexOf(" — ");
        if (separateur < 0) {
            return "- " + ligne + '\n';
        }
        return "- **" + ligne.substring(0, separateur) + "** — "
                + ligne.substring(separateur + 3) + '\n';
    }

    private static Properties libelles() throws IOException {
        Properties libelles = new Properties();
        try (Reader lecteur = new InputStreamReader(
                GuideDuFormateurTest.class.getResourceAsStream("/i18n/libelles.properties"),
                StandardCharsets.UTF_8)) {
            libelles.load(lecteur);
        }
        return libelles;
    }

    private static final String ENTETE = """
            # Guide du formateur — VINA TÉLÉSOIN

            > **Fichier produit, ne pas modifier à la main.** Il est tiré du mode d'emploi livré avec \
            l'application (`telesoin/telesoin-api/telesoin-infrastructure/src/main/resources/aide/modules/`, \
            un fichier par module) et du plan de navigation (`ConfigurationNavigation`). L'essai \
            `GuideDuFormateurTest` échoue dès qu'il ne leur correspond plus ; sa documentation \
            donne la commande qui le régénère.

            ## À qui s'adresse ce guide

            Au technicien de l'organisme public qui assure le soutien des utilisateurs et les forme à \
            l'utilisation de la Solution (Contrat, 0.01.08 a). Il reprend, écran par écran et module \
            par module, le mode d'emploi que chaque utilisateur consulte dans l'application \
            (0.01.08 b), avec en plus les rôles qui ouvrent chaque écran. Il est rédigé en français \
            (Contrat, 10.03).

            ## Ce que l'utilisateur trouve dans l'application

            - **Web** : le bouton « Mode d'emploi » de l'en-tête ouvre l'écran d'aide sur la section \
            de l'écran où l'on se trouve. L'écran d'aide présente aussi le guide de son métier, les \
            parcours des autres métiers et les questions courantes.
            - **Mobile** : l'onglet « Compte » donne accès au mode d'emploi de l'application.
            - **Ce qui est montré** : seules les sections des modules activés pour l'établissement, \
            et celles des écrans que la personne peut ouvrir. Un établissement qui n'a pas activé un \
            module ne voit ni ses écrans ni leur documentation ; une formation se prépare donc avec \
            la liste des modules activés de l'établissement, que l'exploitation de la plateforme \
            tient au registre des établissements.
            - **Mise à jour** : le mode d'emploi est livré avec chaque version de l'application ; ce \
            guide est régénéré dans le même changement.

            ## Comment lire la suite

            Une partie par module. Pour chaque **écran** : où il se trouve, les rôles qui l'ouvrent, \
            puis ce qu'on y fait, les règles à connaître et les difficultés courantes. Les \
            **parcours** décrivent l'enchaînement des écrans pour un métier ; les rubriques \
            **Dépannage** répondent aux questions les plus fréquentes.
            """;
}
