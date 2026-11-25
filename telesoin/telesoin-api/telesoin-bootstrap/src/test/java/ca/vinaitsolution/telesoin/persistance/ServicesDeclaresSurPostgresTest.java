package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Decision;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Prestation;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesDeclaresReconnus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Services déclarés par les partenaires sur PostgreSQL (critère 8.5; ADR-0081, Liquibase 122). */
@DisplayName("Services déclarés par les partenaires sur PostgreSQL (critère 8.5; Liquibase 122)")
class ServicesDeclaresSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotServicesDeclares services;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ServicesDeclaresReconnus reconnus;

    @Test
    @DisplayName("un service se déclare, se décide une fois, se lit par mandat dans son seul établissement; rien ne se réécrit")
    void declarerEtDecider() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = UUID.randomUUID();
        PartenairesDEssai.peupler(jdbc, ici, louise, "declare");
        Map<String, Object> mandat = jdbc.queryForMap("select identifiant, partenaire_id from mandat_partenaire "
                + "where usager_id = ?", louise);
        UUID leMandat = (UUID) mandat.get("identifiant");
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        ServiceDeclareParLePartenaire bain = new ServiceDeclareParLePartenaire(UUID.randomUUID(), ici, leMandat,
                (UUID) mandat.get("partenaire_id"), new IdentifiantUsager(louise),
                new Prestation(LocalDate.of(2027, 1, 13), 45, "Aide au bain"), "julie", le, Optional.empty());
        ServiceDeclareParLePartenaire appel = new ServiceDeclareParLePartenaire(UUID.randomUUID(), ici, leMandat,
                (UUID) mandat.get("partenaire_id"), new IdentifiantUsager(louise),
                new Prestation(LocalDate.of(2027, 1, 14), 15, "Appel"), "julie", le.plusSeconds(60), null);
        services.declarer(bain);
        services.declarer(appel);
        ServiceDeclareParLePartenaire conteste = appel.decider(new Decision(false, "Aucun appel", "inf.a",
                le.plusSeconds(120)));
        services.decider(conteste);

        ContexteAutorisation contexte = new ContexteAutorisation("inf.a", ici, Set.of(), Set.of());
        assertThat(services.service(contexte, appel.identifiant())).contains(conteste);
        assertThat(services.desMandats(contexte, List.of(leMandat)))
                .filteredOn(un -> un.declarePar().equals("julie")).containsExactly(conteste, bain);
        assertThat(services.desMandats(contexte, List.of())).isEmpty();
        ContexteAutorisation ailleurs = new ContexteAutorisation("x", nouvelEtablissement(), Set.of(), Set.of());
        assertThat(services.service(ailleurs, bain.identifiant())).isEmpty();
        assertThat(services.desMandats(ailleurs, List.of(leMandat))).isEmpty();
        assertThatThrownBy(() -> services.decider(conteste)).as("une décision ne se consigne qu'une fois")
                .hasMessageContaining("decision_service_declare");
        assertThatThrownBy(() -> jdbc.update("update service_declare_partenaire set duree_minutes = 5 where "
                + "identifiant = ?", bain.identifiant())).hasMessageContaining("en ajout seul");
        assertThatThrownBy(() -> jdbc.update("insert into decision_service_declare (service_id, etablissement, "
                + "usager_id, reconnu, decide_par, decide_le) values (?, ?, ?, false, 'x', now())", bain.identifiant(),
                ici.code(), louise)).as("contestation sans motif").hasMessageContaining("ck_decision_service_declare_motif");

        UUID partenaire = (UUID) mandat.get("partenaire_id");
        services.decider(bain.decider(new Decision(true, null, "inf.a", le.plusSeconds(180))));
        assertThat(reconnus.duPrestataire(contexte, partenaire, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31)))
                .as("critère 8.5 (ADR-0119) : seul le service reconnu compte, au service de son mandat")
                .singleElement().satisfies(realise -> {
                    assertThat(realise.usager()).isEqualTo(new IdentifiantUsager(louise));
                    assertThat(realise.jour()).isEqualTo(LocalDate.of(2027, 1, 13));
                    assertThat(realise.duree()).isEqualTo(java.time.Duration.ofMinutes(45));
                    assertThat(realise.service().valeur()).isEqualTo(jdbc.queryForObject("select service_valeur_id "
                            + "from mandat_partenaire where identifiant = ?", UUID.class, leMandat));
                });
        assertThat(reconnus.duPrestataire(contexte, partenaire, LocalDate.of(2027, 1, 14), LocalDate.of(2027, 1, 31)))
                .isEmpty();
        assertThat(reconnus.duPrestataire(ailleurs, partenaire, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31)))
                .isEmpty();
    }
}
