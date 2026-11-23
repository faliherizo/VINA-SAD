package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelTenu;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelsTenus;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDAppel;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDAppel;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Appels tenus et appels reliés aux occurrences sur PostgreSQL (critère 5.8; ADR-0074, Liquibase 116). */
@DisplayName("Appels des occurrences sur PostgreSQL (critère 5.8; Liquibase 116)")
class AppelsDesOccurrencesSurPostgresTest extends SurPostgresReel {

    @Autowired private AppelsTenus appels;
    @Autowired private DepotLiensDAppel liens;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConsulterLesReferentiels referentiels;

    private UUID appel(IdentifiantEtablissement ici, UUID usager, LocalDateTime ouvert, boolean abouti) {
        UUID identifiant = UUID.randomUUID();
        // La nature d'un appel est une valeur du référentiel, semé au premier chargement pour l'établissement.
        UUID nature = referentiels.referentiel(ici, SessionAppel.REFERENTIEL_DE_LA_NATURE).valeurs().getFirst().id()
                .valeur();
        jdbc.update("insert into session_appel (identifiant, usager_id, etablissement, nature_valeur_id, avec_video, "
                        + "ouvert_par, ouvert_a, etat, demarre_a, termine_a) values (?, ?, ?, ?, true, 'inf.a', ?, ?, ?, ?)",
                identifiant, usager, ici.code(), nature, Timestamp.valueOf(ouvert), abouti ? "TERMINE" : "MANQUE",
                abouti ? Timestamp.valueOf(ouvert.plusMinutes(1)) : null,
                abouti ? Timestamp.valueOf(ouvert.plusMinutes(26)) : null);
        return identifiant;
    }

    @Test
    @DisplayName("les appels de l'usager sur la période se lisent; un lien s'ajoute une fois et ne se réécrit pas")
    void appelsEtLiens() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation inf = new ContexteAutorisation("inf.a", ici, Set.of(), Set.of());
        UUID louise = UUID.randomUUID();
        LocalDateTime neufHeures = LocalDateTime.of(2027, 3, 1, 14, 0);
        UUID abouti = appel(ici, louise, neufHeures, true);
        UUID manque = appel(ici, louise, neufHeures.plusHours(2), false);
        appel(ici, louise, neufHeures.plusDays(1), true);
        appel(ici, UUID.randomUUID(), neufHeures, true);

        List<AppelTenu> lus = appels.deLUsager(inf, new IdentifiantUsager(louise), new Intervalle(
                Instant.parse("2027-03-01T05:00:00Z"), Instant.parse("2027-03-02T05:00:00Z")));
        assertThat(lus).extracting(AppelTenu::appel).containsExactly(abouti, manque);
        assertThat(lus.getFirst().conversation()).isPresent();
        assertThat(lus.getFirst().avecVideo()).isTrue();
        assertThat(lus.get(1).demarreA()).isEmpty();

        UUID occurrence = UUID.randomUUID();
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        LienDAppel lien = new LienDAppel(occurrence, abouti, ici, "inf.a", le);
        liens.lier(lien);
        liens.lier(lien);
        assertThat(liens.deLOccurrence(inf, occurrence)).containsExactly(lien);
        assertThat(liens.deLOccurrence(new ContexteAutorisation("x", nouvelEtablissement(), Set.of(), Set.of()),
                occurrence)).isEmpty();
        assertThatThrownBy(() -> jdbc.update("delete from lien_appel_occurrence where occurrence_id = ?", occurrence))
                .hasMessageContaining("ajout seul");
    }
}
