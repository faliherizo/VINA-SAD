package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.DepotHorairesTypes;
import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Pause;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.horaire.Quart;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rappel.DepotReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.rappel.ReglageDesRappels;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des heures murales (ADR-0252), joué sur chaque SGBD : une heure du jour ({@code LocalTime}) écrite par JPA
 * se lit en SQL telle qu'elle a été saisie, et une heure écrite en SQL — semence, migration, essai — se relit par JPA
 * sans décalage, quel que soit le fuseau de la JVM.
 *
 * <p>{@code hibernate.jdbc.time_zone: UTC} (nécessaire aux instants) faisait passer ces heures par
 * {@code java.sql.Time} et un calendrier UTC : sous {@code -Duser.timezone=America/Toronto}, comme en service, 08:00
 * s'écrivait 13:00. Le fuseau de la JVM est donc imposé à Toronto le temps de chaque essai, puis rendu : l'essai
 * échoue aussi sur un poste ou une chaîne réglés en UTC, où le défaut ne se verrait pas.
 *
 * <p>La lecture SQL passe par un texte ({@code cast(... as varchar)}) : aucune conversion Java ne s'interpose entre la
 * colonne et l'assertion.
 */
public interface ContratDesHeuresMurales extends BaseDuContratJpa {

    ZoneId FUSEAU_DE_SERVICE = ZoneId.of("America/Toronto");
    LocalTime HUIT_HEURES = LocalTime.of(8, 0);
    LocalTime AVANT_MINUIT = LocalTime.of(23, 59);

    /** L'adaptateur du réglage des rappels de l'application démarrée. */
    DepotReglageDesRappels depotDesRappels();

    /** L'adaptateur des horaires types de l'application démarrée. */
    DepotHorairesTypes depotDesHorairesTypes();

    private DepotReglageDesRappels rappels() {
        return sousLaPortee(DepotReglageDesRappels.class, depotDesRappels());
    }

    private DepotHorairesTypes horaires() {
        return sousLaPortee(DepotHorairesTypes.class, depotDesHorairesTypes());
    }

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.heures", etablissement, Set.of(), Set.of());
    }

    /** Ce traitement, sous le fuseau de service imposé à la JVM, rendu ensuite tel qu'il était. */
    private static <T> T sousLeFuseauDeService(Supplier<T> traitement) {
        TimeZone precedent = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone(FUSEAU_DE_SERVICE));
        try {
            return traitement.get();
        } finally {
            TimeZone.setDefault(precedent);
        }
    }

    /** Le texte de la colonne, ramené à {@code hh:mm:ss} : PostgreSQL n'ajoute rien, SQL Server ses fractions. */
    private String heureEnBase(String requete, Object... parametres) {
        String texte = jdbcDeLApplication().queryForObject(requete, String.class, parametres);
        assertThat(texte).as("heure lue en SQL").isNotNull().hasSizeGreaterThanOrEqualTo(8);
        return texte.substring(0, 8);
    }

    @Test
    @DisplayName("rappels : 08:00 et 23:59 écrits par JPA sont 08:00 et 23:59 en base, sous le fuseau de Toronto")
    default void lesHeuresDesRappelsEcritesParJpaSontMuralesEnBase() {
        IdentifiantEtablissement ici = etablissementNeuf();

        sousLeFuseauDeService(() -> {
            rappels().enregistrer(new ReglageDesRappels(ici, HUIT_HEURES, AVANT_MINUIT, Duration.ofHours(4),
                    Duration.ofHours(6), FUSEAU_DE_SERVICE));
            return null;
        });

        assertThat(heureEnBase("select cast(debut_journee as varchar(16)) from reglage_rappels where etablissement = ?",
                ici.code())).isEqualTo("08:00:00");
        assertThat(heureEnBase("select cast(fin_journee as varchar(16)) from reglage_rappels where etablissement = ?",
                ici.code())).isEqualTo("23:59:00");
        assertThat(sousLeFuseauDeService(() -> rappels().reglageDe(dans(ici)))).hasValueSatisfying(relu -> {
            assertThat(relu.debutDeLaJournee()).isEqualTo(HUIT_HEURES);
            assertThat(relu.finDeLaJournee()).isEqualTo(AVANT_MINUIT);
        });
    }

    @Test
    @DisplayName("rappels : une journée 00:00–23:59 écrite en SQL se relit par JPA sans décalage")
    default void lesHeuresDesRappelsEcritesEnSqlSeRelisentSansDecalage() {
        IdentifiantEtablissement ici = etablissementNeuf();
        jdbcDeLApplication().update("insert into reglage_rappels (etablissement, debut_journee, fin_journee, "
                + "avance_minutes, grace_minutes, fuseau) values (?, '00:00', '23:59', 240, 360, ?)", ici.code(),
                FUSEAU_DE_SERVICE.getId());

        assertThat(sousLeFuseauDeService(() -> rappels().reglageDe(dans(ici)))).hasValueSatisfying(relu -> {
            assertThat(relu.debutDeLaJournee()).isEqualTo(LocalTime.MIDNIGHT);
            assertThat(relu.finDeLaJournee()).isEqualTo(AVANT_MINUIT);
        });
    }

    @Test
    @DisplayName("horaires types : quart et pause écrits par JPA gardent leurs heures en base; la date d'effet aussi")
    default void lesHeuresDesHorairesTypesEcritesParJpaSontMuralesEnBase() {
        IdentifiantEtablissement ici = etablissementNeuf();
        LocalDate effet = LocalDate.parse("2026-12-14");
        HoraireType version = new HoraireType(UUID.randomUUID(), ici, "inf.roy", 1, effet,
                List.of(new Quart(DayOfWeek.MONDAY, new PlageDuJour(HUIT_HEURES, AVANT_MINUIT,
                        List.of(new Pause(LocalTime.of(12, 0), LocalTime.of(12, 30)))))),
                List.of(), "chef.roy", Instant.parse("2026-12-13T15:00:00Z"));

        sousLeFuseauDeService(() -> {
            horaires().ajouter(version);
            return null;
        });

        Object horaire = dialecte().versBase(version.identifiant());
        assertThat(heureEnBase("select cast(debut as varchar(16)) from horaire_type_quart where horaire_id = ?",
                horaire)).isEqualTo("08:00:00");
        assertThat(heureEnBase("select cast(fin as varchar(16)) from horaire_type_quart where horaire_id = ?",
                horaire)).isEqualTo("23:59:00");
        assertThat(heureEnBase("select cast(p.debut as varchar(16)) from horaire_type_pause p "
                + "join horaire_type_quart q on q.identifiant = p.quart_id where q.horaire_id = ?", horaire)).isEqualTo("12:00:00");
        // Les dates passent par java.sql.Date sans calendrier : hibernate.jdbc.time_zone ne les touche pas (ADR-0252).
        assertThat(jdbcDeLApplication().queryForObject("select cast(date_effet as varchar(10)) from horaire_type "
                + "where identifiant = ?", String.class, horaire)).isEqualTo("2026-12-14");
        assertThat(sousLeFuseauDeService(() -> horaires().versionsDe(dans(ici), "inf.roy"))).containsExactly(version);
    }
}
