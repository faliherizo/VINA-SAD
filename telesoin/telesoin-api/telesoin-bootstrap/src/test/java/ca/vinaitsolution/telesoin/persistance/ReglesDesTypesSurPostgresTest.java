package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotReglesDesTypes;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.PlageDAcces;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import ca.vinaitsolution.telesoin.domain.partenaire.SecondFacteurExige;
import ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Règles par type de prestataire sur PostgreSQL (critère 8.3; ADR-0141, Liquibase 191 et 192) : versions figées en
 * JSON, relues telles qu'elles ont été publiées, en ajout seul et cloisonnées; reprise des deux anciens attributs.
 */
@DisplayName("Règles par type de prestataire sur PostgreSQL (critère 8.3; Liquibase 191-192, 350)")
class ReglesDesTypesSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotReglesDesTypes regles;
    @Autowired private JdbcTemplate jdbc;

    private UUID valeur(IdentifiantEtablissement ici, String type, String code, boolean actif) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, ?)", id, ici.code(), type, code, actif);
        return id;
    }

    @Test
    @DisplayName("publier, relire la plus récente et l'historique; un numéro pris est refusé; rien ne se réécrit")
    void versions() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantValeur type = new IdentifiantValeur(valeur(ici, "type-de-partenaire", "RI-ESSAI", true));
        IdentifiantValeur categorie = new IdentifiantValeur(UUID.randomUUID());
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        ReglesDuTypeDePartenaire ouvertes = new ReglesDuTypeDePartenaire(
                EnumSet.of(FonctionDuPortail.MESSAGES, FonctionDuPortail.ORIENTATIONS),
                EnumSet.of(RenseignementDuDossier.ECHEANCE), Set.of(categorie), Set.of(), Optional.of(90),
                SecondFacteurExige.APPLICATION_D_AUTHENTIFICATION,
                List.of(new PlageDAcces(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), LocalTime.of(8, 0),
                        LocalTime.of(17, 30))), Optional.of(3), false);
        VersionDesReglesDuType premiere = VersionDesReglesDuType.premiere(ici, type, ReglesDuTypeDePartenaire.fermees(),
                new VersionDesReglesDuType.Signature("admin", le, "Création"));
        VersionDesReglesDuType deuxieme = premiere.suivante(ouvertes,
                new VersionDesReglesDuType.Signature("admin", le.plusSeconds(1), "Entente 2027"));

        assertThat(regles.publier(premiere)).isTrue();
        assertThat(regles.publier(deuxieme)).isTrue();
        assertThat(regles.publier(deuxieme)).as("numéro déjà pris").isFalse();

        ContexteAutorisation contexte = new ContexteAutorisation("admin", ici, Set.of(), Set.of());
        assertThat(regles.enVigueur(contexte, type)).contains(deuxieme);
        assertThat(regles.versions(contexte, type)).containsExactly(deuxieme, premiere);
        assertThat(regles.enVigueurDeLEtablissement(contexte)).containsExactly(deuxieme);
        ContexteAutorisation ailleurs = new ContexteAutorisation("x", nouvelEtablissement(), Set.of(), Set.of());
        assertThat(regles.enVigueur(ailleurs, type)).isEmpty();
        assertThat(regles.enVigueurDeLEtablissement(ailleurs)).isEmpty();
        assertThatThrownBy(() -> jdbc.update("update regles_type_partenaire set motif = 'x' where type_valeur_id = ?",
                type.valeur())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from regles_type_partenaire where type_valeur_id = ?",
                type.valeur())).hasMessageContaining("ajout seul");
        assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = 'regles_type_partenaire'",
                Boolean.class)).as("cloisonnée (ADR-0090)").isTrue();
    }

    @Test
    @DisplayName("192 : les deux attributs deviennent la version 1, sans rien changer de ce que le portail offrait")
    void repriseDesAttributs() throws IOException {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID ouvert = valeur(ici, "type-de-partenaire", "REPRISE-OUVERT", true);
        UUID sansConfirmation = valeur(ici, "type-de-partenaire", "REPRISE-SANS-CONF", true);
        UUID ferme = valeur(ici, "type-de-partenaire", "REPRISE-FERME", true);
        jdbc.update("insert into attribut_referentiel (valeur_id, cle, valeur) values (?, 'accesAuPortail', 'true'), "
                + "(?, 'confirmeLesServices', 'true'), (?, 'accesAuPortail', 'true'), (?, 'confirmeLesServices', "
                + "'false'), (?, 'accesAuPortail', 'false')", ouvert, ouvert, sansConfirmation, sansConfirmation, ferme);
        UUID inactive = valeur(ici, "categorie-de-piece-jointe", "REPRISE-INACTIVE", false);
        List<UUID> actives = jdbc.queryForList("select id from valeur_referentiel where etablissement = ? and "
                + "type_cle = 'categorie-de-piece-jointe' and actif", UUID.class, ici.code());

        jdbc.execute(repriseLimiteeA(ici));

        ContexteAutorisation contexte = new ContexteAutorisation("admin", ici, Set.of(), Set.of());
        ReglesDuTypeDePartenaire toutes = regles.enVigueur(contexte, new IdentifiantValeur(ouvert)).orElseThrow()
                .regles();
        // La reprise (192) rend ce que le portail offrait alors; les plans partagés (ADR-0178), venus après, ne s'ouvrent
        // que par un geste de l'administration : refus par défaut.
        assertThat(toutes.fonctions()).containsExactlyInAnyOrderElementsOf(
                EnumSet.complementOf(EnumSet.of(FonctionDuPortail.PLANS_PARTAGES)));
        assertThat(toutes.renseignements()).containsExactlyInAnyOrderElementsOf(
                EnumSet.complementOf(EnumSet.of(RenseignementDuDossier.PLAN_COMPLET)));
        assertThat(toutes.piecesVisibles()).extracting(IdentifiantValeur::valeur)
                .containsExactlyInAnyOrderElementsOf(actives).doesNotContain(inactive);
        assertThat(toutes.piecesDeposables()).isEqualTo(toutes.piecesVisibles());
        assertThat(jdbc.queryForObject("select regles::jsonb ->> 'secondFacteurExige' from regles_type_partenaire "
                + "where type_valeur_id = ? and version = 1", String.class, ouvert)).as("192 tel quel").isEqualTo("false");
        assertThat(toutes.secondFacteur()).as("relue avec le facteur de la plateforme (ADR-0234)")
                .isEqualTo(SecondFacteurExige.APPLICATION_D_AUTHENTIFICATION);
        assertThat(toutes.dureeMaximaleDuMandat()).isEmpty();
        assertThat(toutes.comptesMaximum()).isEmpty();
        assertThat(toutes.approbationDesServicesDeclares()).isTrue();
        assertThat(toutes.plages()).singleElement().satisfies(plage -> {
            assertThat(plage.jours()).containsExactlyInAnyOrder(DayOfWeek.values());
            assertThat(plage.debut()).isEqualTo(LocalTime.MIDNIGHT);
            assertThat(plage.fin()).isEqualTo(LocalTime.of(23, 59));
        });
        assertThat(regles.enVigueur(contexte, new IdentifiantValeur(sansConfirmation)).orElseThrow().regles()
                .fonctions()).hasSize(FonctionDuPortail.values().length - 2)
                .doesNotContain(FonctionDuPortail.CONFIRMATION_DES_SERVICES, FonctionDuPortail.PLANS_PARTAGES);
        VersionDesReglesDuType fermee = regles.enVigueur(contexte, new IdentifiantValeur(ferme)).orElseThrow();
        assertThat(fermee.regles().ouvreLePortail()).isFalse();
        assertThat(fermee.signature().par()).isEqualTo("plateforme");
        assertThat(jdbc.queryForObject("select count(*) from attribut_referentiel where valeur_id in (?, ?, ?)",
                Integer.class, ouvert, sansConfirmation, ferme)).as("attributs retirés").isZero();
    }

    @Test
    @DisplayName("350 (US-624) : le type qui n'exigeait aucun second facteur reçoit une version qui l'exige; rien ne se "
            + "réécrit")
    void secondFacteurObligatoire() throws IOException {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID sansFacteur = valeur(ici, "type-de-partenaire", "SANS-FACTEUR", true);
        UUID avecFacteur = valeur(ici, "type-de-partenaire", "AVEC-FACTEUR", true);
        UUID nouveau = valeur(ici, "type-de-partenaire", "NOUVEAU", true);
        jdbc.update("insert into regles_type_partenaire (etablissement, type_valeur_id, version, regles, motif, "
                + "signe_par, signe_le) values (?, ?, 1, '{\"fonctions\":[\"MESSAGES\"],\"secondFacteurExige\":true}', "
                + "'v1', 'admin', now()), (?, ?, 1, '{\"fonctions\":[\"MESSAGES\"],\"secondFacteurExige\":true}', "
                + "'v1', 'admin', now()), (?, ?, 2, '{\"fonctions\":[\"ORIENTATIONS\"],\"comptesMaximum\":4,"
                + "\"secondFacteurExige\":false}', 'v2', 'admin', now()), (?, ?, 1, '{\"fonctions\":[],"
                + "\"secondFacteurExige\":true}', 'v1', 'admin', now())", ici.code(), sansFacteur, ici.code(),
                avecFacteur, ici.code(), sansFacteur, ici.code(), nouveau);
        jdbc.update("insert into regles_type_partenaire (etablissement, type_valeur_id, version, regles, motif, "
                + "signe_par, signe_le) values (?, ?, 2, '{\"fonctions\":[],\"secondFacteur\":"
                + "\"APPLICATION_D_AUTHENTIFICATION\"}', 'v2', 'admin', now())", ici.code(), nouveau);

        jdbc.execute(secondFacteurObligatoireLimiteA(ici));
        jdbc.execute(secondFacteurObligatoireLimiteA(ici));

        ContexteAutorisation contexte = new ContexteAutorisation("admin", ici, Set.of(), Set.of());
        VersionDesReglesDuType migree = regles.enVigueur(contexte, new IdentifiantValeur(sansFacteur)).orElseThrow();
        assertThat(migree.numero()).isEqualTo(3);
        assertThat(migree.signature().par()).isEqualTo("plateforme");
        assertThat(migree.signature().motif()).contains("Q16").contains("ADR-0234");
        assertThat(migree.regles().secondFacteur()).isEqualTo(SecondFacteurExige.APPLICATION_D_AUTHENTIFICATION);
        assertThat(migree.regles().fonctions()).as("le reste inchangé").containsExactly(FonctionDuPortail.ORIENTATIONS);
        assertThat(migree.regles().comptesMaximum()).contains(4);
        assertThat(jdbc.queryForObject("select regles from regles_type_partenaire where type_valeur_id = ? and "
                + "version = 3", String.class, sansFacteur)).contains("\"secondFacteur\": \"APPLICATION_D_AUTHENTIFICATION\"")
                .doesNotContain("secondFacteurExige");
        assertThat(jdbc.queryForObject("select regles from regles_type_partenaire where type_valeur_id = ? and "
                + "version = 2", String.class, sansFacteur)).as("la version publiée reste telle quelle")
                .contains("\"secondFacteurExige\":false");
        assertThat(regles.versions(contexte, new IdentifiantValeur(avecFacteur))).as("exigeait déjà").hasSize(1);
        assertThat(regles.versions(contexte, new IdentifiantValeur(nouveau))).as("déjà au nouveau format").hasSize(2);
    }

    /** Le changement 350 tel que Liquibase l'exécute, borné à cet établissement. */
    private static String secondFacteurObligatoireLimiteA(IdentifiantEtablissement ici) throws IOException {
        String fichier = Files.readString(Path.of("src", "main", "resources", "db", "changelog",
                "350-second-facteur-obligatoire-aux-partenaires.sql"), StandardCharsets.UTF_8);
        String insertion = fichier.substring(fichier.indexOf("insert into"), fichier.indexOf("comment on column"));
        return insertion.replace("where r.version =", "where r.etablissement = '" + ici.code() + "' and r.version =");
    }

    /** Le changement 192 tel que Liquibase l'exécute, borné à cet établissement pour ne pas toucher aux autres essais. */
    private static String repriseLimiteeA(IdentifiantEtablissement ici) throws IOException {
        String fichier = Files.readString(Path.of("src", "main", "resources", "db", "changelog",
                "192-reprise-des-regles-par-type.sql"), StandardCharsets.UTF_8);
        String postgres = fichier.substring(fichier.indexOf("insert into"), fichier.indexOf("--changeset telesoin:192-"
                + "reprise-des-regles-par-type-h2"));
        return postgres.replace("where v.type_cle = 'type-de-partenaire';",
                        "where v.type_cle = 'type-de-partenaire' and v.etablissement = '" + ici.code() + "';")
                .replace("where cle in ('accesAuPortail', 'confirmeLesServices')",
                        "where cle in ('accesAuPortail', 'confirmeLesServices') and valeur_id in (select id from "
                        + "valeur_referentiel where etablissement = '" + ici.code() + "')");
    }
}
