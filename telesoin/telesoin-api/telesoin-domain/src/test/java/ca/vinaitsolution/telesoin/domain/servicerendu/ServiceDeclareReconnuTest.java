package ca.vinaitsolution.telesoin.domain.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Service déclaré reconnu devenu le service rendu d'une occurrence (critère 8.5, ADR-0135)")
class ServiceDeclareReconnuTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(3, 1));
    private static final IdentifiantUsager MARC = new IdentifiantUsager(new UUID(3, 2));
    private static final UUID DEMANDE = new UUID(2, 1);
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final Instant NEUF_HEURES = Instant.parse("2027-03-01T14:00:00Z");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final IdentifiantValeur SOINS = new IdentifiantValeur(new UUID(5, 1));
    private static final MandatsDesPartenaires.MandatConfie MANDAT = new MandatsDesPartenaires.MandatConfie(DEMANDE,
            SAD, Instant.parse("2027-02-01T00:00:00Z"), Optional.empty());

    private final ServiceDeclareReconnu reconnu = new ServiceDeclareReconnu(new UUID(9, 1), LOUISE, MANDAT, JOUR,
            Duration.ofMinutes(45), "pilote", MAINTENANT);

    private static OccurrencePrevue prevue(Instant debut, LocalDate jour, IdentifiantUsager usager, boolean annulee,
                                           UUID demande, String lieu) {
        return new OccurrencePrevue(UUID.randomUUID(), new UUID(6, 1), ICI, SAD, Optional.ofNullable(usager), jour,
                new Intervalle(debut, debut.plus(Duration.ofHours(1))), annulee, Set.of("inf.a"), SOINS, lieu,
                Duration.ofHours(1), Optional.ofNullable(demande), Optional.empty());
    }

    private static OccurrencePrevue prevue(Instant debut) {
        return prevue(debut, JOUR, LOUISE, false, DEMANDE, "Domicile");
    }

    @Test
    @DisplayName("l'occurrence concernée est la première du jour, active, du même usager, couverte par le mandat, "
            + "avec un lieu, sans service rendu et terminée")
    void occurrenceConcernee() {
        OccurrencePrevue apresMidi = prevue(NEUF_HEURES.plus(Duration.ofHours(5)));
        OccurrencePrevue matin = prevue(NEUF_HEURES);
        OccurrencePrevue rendue = prevue(NEUF_HEURES.minus(Duration.ofHours(2)));
        List<OccurrencePrevue> ecartees = List.of(
                prevue(NEUF_HEURES.minusSeconds(60), JOUR, LOUISE, true, DEMANDE, "Domicile"),
                prevue(NEUF_HEURES.minusSeconds(120), JOUR.minusDays(1), LOUISE, false, DEMANDE, "Domicile"),
                prevue(NEUF_HEURES.minusSeconds(180), JOUR, MARC, false, DEMANDE, "Domicile"),
                prevue(NEUF_HEURES.minusSeconds(240), JOUR, null, false, DEMANDE, "Domicile"),
                prevue(NEUF_HEURES.minusSeconds(300), JOUR, LOUISE, false, new UUID(2, 2), "Domicile"),
                prevue(NEUF_HEURES.minusSeconds(360), JOUR, LOUISE, false, DEMANDE, " "),
                prevue(NEUF_HEURES.minusSeconds(420), JOUR, LOUISE, false, DEMANDE, null));
        List<OccurrencePrevue> toutes = new java.util.ArrayList<>(ecartees);
        toutes.addAll(List.of(apresMidi, matin, rendue));

        assertThat(reconnu.occurrenceConcernee(toutes, Set.of(rendue.identifiant()), MAINTENANT)).contains(matin);
        assertThat(reconnu.occurrenceConcernee(ecartees, Set.of(), MAINTENANT)).isEmpty();
    }

    @Test
    @DisplayName("une occurrence dont la fin, avec la durée déclarée, est encore à venir n'est pas concernée")
    void finAVenir() {
        OccurrencePrevue matin = prevue(NEUF_HEURES);

        assertThat(reconnu.occurrenceConcernee(List.of(matin), Set.of(), NEUF_HEURES.plus(Duration.ofMinutes(44))))
                .isEmpty();
        assertThat(reconnu.occurrenceConcernee(List.of(matin), Set.of(), NEUF_HEURES.plus(Duration.ofMinutes(45))))
                .contains(matin);
    }

    @Test
    @DisplayName("le service rendu est réalisé, du début prévu pendant la durée déclarée, saisi a posteriori et cité")
    void serviceRendu() {
        OccurrencePrevue matin = prevue(NEUF_HEURES);
        Statut realise = new Statut(new IdentifiantValeur(new UUID(7, 1)), NatureDeRealisation.REALISE);

        ServiceRendu service = reconnu.serviceRendu(new UUID(1, 1), new UUID(1, 2), matin, realise);

        assertThat(service.identifiant()).isEqualTo(new UUID(1, 1));
        assertThat(service.entete().occurrence()).isEqualTo(matin.identifiant());
        assertThat(service.entete().usager()).contains(LOUISE);
        VersionDuServiceRendu version = service.enVigueur();
        assertThat(version.identifiant()).isEqualTo(new UUID(1, 2));
        assertThat(version.constat().nature()).isEqualTo(NatureDeRealisation.REALISE);
        assertThat(version.constat().service()).isEqualTo(SOINS);
        assertThat(version.constat().realisation()).hasValueSatisfying(realisation -> {
            assertThat(realisation.periode()).isEqualTo(new Intervalle(NEUF_HEURES, NEUF_HEURES.plusSeconds(45 * 60)));
            assertThat(realisation.duree()).isEqualTo(Duration.ofMinutes(45));
            assertThat(realisation.lieu()).isEqualTo("Domicile");
        });
        assertThat(version.signature().mode()).isEqualTo(ModeDeConfirmation.SAISIE_ADMINISTRATIVE);
        assertThat(version.signature().auteur()).isEqualTo("pilote");
        assertThat(version.signature().le()).isEqualTo(MAINTENANT);
        assertThat(version.signature().provenance()).contains(ServiceDeclareReconnu.PROVENANCE + new UUID(9, 1));
    }

    @Test
    @DisplayName("un statut qui n'est pas « réalisé » est refusé")
    void statutRealiseExige() {
        Statut partiel = new Statut(new IdentifiantValeur(new UUID(7, 2)), NatureDeRealisation.PARTIELLEMENT_REALISE);

        assertThatThrownBy(() -> reconnu.serviceRendu(new UUID(1, 1), new UUID(1, 2), prevue(NEUF_HEURES), partiel))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("réalisé");
    }

    @Test
    @DisplayName("un service reconnu incomplet est refusé")
    void incomplet() {
        UUID declaration = new UUID(9, 1);
        Duration duree = Duration.ofMinutes(45);
        List<Runnable> incomplets = List.of(
                () -> new ServiceDeclareReconnu(null, LOUISE, MANDAT, JOUR, duree, "p", MAINTENANT),
                () -> new ServiceDeclareReconnu(declaration, null, MANDAT, JOUR, duree, "p", MAINTENANT),
                () -> new ServiceDeclareReconnu(declaration, LOUISE, null, JOUR, duree, "p", MAINTENANT),
                () -> new ServiceDeclareReconnu(declaration, LOUISE, MANDAT, null, duree, "p", MAINTENANT),
                () -> new ServiceDeclareReconnu(declaration, LOUISE, MANDAT, JOUR, null, "p", MAINTENANT),
                () -> new ServiceDeclareReconnu(declaration, LOUISE, MANDAT, JOUR, duree, "p", null),
                () -> new ServiceDeclareReconnu(declaration, LOUISE, MANDAT, JOUR, duree, null, MAINTENANT),
                () -> new ServiceDeclareReconnu(declaration, LOUISE, MANDAT, JOUR, duree, " ", MAINTENANT));
        incomplets.forEach(incomplet -> assertThatThrownBy(incomplet::run).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("déclaration"));
    }
}
