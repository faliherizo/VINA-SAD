package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plan.CiblerLesTypesDePlan;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.CiblageDuTypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotCiblagesDesTypesDePlan;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Devis 4.1 et 4.9 — sur la vraie base (Liquibase 099, ADR-0056) : une règle de consignation porte désormais un
 * type de plan ou un paramètre mesuré; le ciblage d'un type de plan se relit dimension par dimension, le plus
 * récent fait foi, et la base refuse de le réécrire ou de l'effacer.
 */
@DisplayName("Consignation des plans et des mesures, ciblage des types de plan sur PostgreSQL (Liquibase 099)")
class ConsignationDesPlansSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotReglesDeConsignation regles;
    @Autowired private DepotCiblagesDesTypesDePlan ciblages;
    @Autowired private CiblerLesTypesDePlan cibler;
    @Autowired private ConsulterLesReferentiels referentiels;
    @Autowired private JdbcTemplate jdbc;

    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private IdentifiantEtablissement ici;
    private ContexteAutorisation pilote;

    @BeforeEach
    void preparer() {
        ici = nouvelEtablissement();
        pilote = new ContexteAutorisation("pilote.essai", ici, Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    private IdentifiantValeur valeur(String type, String code) {
        return new IdentifiantValeur(UUID.fromString(referentiels.options(pilote, type, null, "fr").stream()
                .filter(vue -> vue.code().equals(code)).findFirst().orElseThrow().id()));
    }

    @Test
    @DisplayName("une règle de type de plan et une règle de paramètre s'enregistrent et se relisent")
    void nouvellesNatures() {
        IdentifiantValeur infirmiere = valeur("profession", "INFIRMIERE");
        String pti = valeur(TypeDePlan.REFERENTIEL, "PTI").valeur().toString();
        SignatureDeVersion admin = new SignatureDeVersion("admin", t0);
        regles.definir(new RegleDeConsignation(ici, NatureDeConsignation.TYPE_DE_PLAN, pti, Set.of(infirmiere), true,
                Optional.of(admin)));
        regles.definir(new RegleDeConsignation(ici, NatureDeConsignation.PARAMETRE_DE_MESURE, "GLYCEMIE",
                Set.of(infirmiere), false, Optional.of(admin)));

        assertThat(regles.enVigueur(ici, NatureDeConsignation.TYPE_DE_PLAN, pti))
                .hasValueSatisfying(regle -> assertThat(regle.champsAutorises()).containsExactly(infirmiere));
        assertThat(regles.enVigueur(ici, NatureDeConsignation.PARAMETRE_DE_MESURE, "GLYCEMIE"))
                .hasValueSatisfying(regle -> assertThat(regle.motifDeCorrectionExige()).isFalse());
        assertThatThrownBy(() -> jdbc.update("insert into regle_de_consignation (identifiant, etablissement, nature, "
                + "reference, motif_correction_exige, definie_par, definie_a) values (?, ?, 'INCONNUE', 'X', true, "
                + "'admin', now())", UUID.randomUUID(), ici.code())).as("nature hors de la liste")
                .hasMessageContaining("ck_regle_de_consignation_nature");
    }

    @Test
    @DisplayName("le ciblage le plus récent fait foi, dimension par dimension; un ciblage vide se relit universel")
    void ciblagesEnVigueur() {
        IdentifiantValeur pti = valeur(TypeDePlan.REFERENTIEL, "PTI");
        IdentifiantValeur pi = valeur(TypeDePlan.REFERENTIEL, "PI");
        ciblages.definir(new CiblageDuTypeDePlan(ici, pti, new Applicabilite(Set.of("INFIRMIERE"), Set.of(), Set.of(),
                Set.of(), Set.of(), Set.of()), Optional.of(new SignatureDeVersion("pilote", t0))));
        Applicabilite complete = new Applicabilite(Set.of("INFIRMIERE", "MEDECIN"), Set.of("ROLE_TS_INTERVENANT"),
                Set.of("SOINS"), Set.of("SAD"), Set.of("T1"), Set.of("DOMICILE"));
        ciblages.definir(new CiblageDuTypeDePlan(ici, pti, complete,
                Optional.of(new SignatureDeVersion("pilote", t0.plusSeconds(5)))));
        ciblages.definir(new CiblageDuTypeDePlan(ici, pi, Applicabilite.UNIVERSELLE,
                Optional.of(new SignatureDeVersion("pilote", t0))));

        List<CiblageDuTypeDePlan> lus = ciblages.enVigueur(ici);

        assertThat(lus).extracting(CiblageDuTypeDePlan::type).containsExactlyInAnyOrder(pti, pi);
        assertThat(lus).filteredOn(ciblage -> ciblage.type().equals(pti)).singleElement().satisfies(ciblage -> {
            assertThat(ciblage.applicabilite()).isEqualTo(complete);
            assertThat(ciblage.definition()).contains(new SignatureDeVersion("pilote", t0.plusSeconds(5)));
        });
        assertThat(lus).filteredOn(ciblage -> ciblage.type().equals(pi)).singleElement()
                .satisfies(ciblage -> assertThat(ciblage.applicabilite().estUniverselle()).isTrue());
        assertThat(ciblages.enVigueur(nouvelEtablissement())).isEmpty();
    }

    @Test
    @DisplayName("cibler un type de plan est journalisé; la base refuse de réécrire ou d'effacer un ciblage")
    void journalEtAjoutSeul() {
        cibler.cibler(pilote, valeur(TypeDePlan.REFERENTIEL, "PTI").valeur(), new Applicabilite(Set.of("INFIRMIERE"),
                Set.of(), Set.of(), Set.of(), Set.of(), Set.of()));

        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and reussi = true", Integer.class, ici.code(), "CIBLER_UN_TYPE_DE_PLAN")).isOne();
        for (String table : List.of("type_de_plan_ciblage", "type_de_plan_ciblage_code")) {
            assertThatThrownBy(() -> jdbc.update("update " + table + " set etablissement = etablissement "
                    + "where etablissement = ?", ici.code())).as("modification de " + table)
                    .hasMessageContaining("refusé");
            assertThatThrownBy(() -> jdbc.update("delete from " + table + " where etablissement = ?", ici.code()))
                    .as("suppression de " + table).hasMessageContaining("refusé");
        }
    }
}
