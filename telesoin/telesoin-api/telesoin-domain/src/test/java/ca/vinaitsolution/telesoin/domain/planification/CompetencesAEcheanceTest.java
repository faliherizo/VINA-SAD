package ca.vinaitsolution.telesoin.domain.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-582 (ADR-0185) — une compétence reconnue porte une date de validité incluse; échue au jour de l'occurrence,
 * elle lève COMPETENCE_ECHUE (et non COMPETENCE_MANQUANTE); le relevé dit ce qui échoit dans l'horizon, échu compris.
 */
@DisplayName("Compétences à échéance (US-582)")
class CompetencesAEcheanceTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantValeur PERMIS = new IdentifiantValeur(new UUID(4, 1));
    private static final IdentifiantValeur RCR = new IdentifiantValeur(new UUID(4, 2));
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 11, 23);
    private static final Instant NEUF_HEURES = Instant.parse("2026-11-24T14:00:00Z");
    private static final Intervalle VISITE = new Intervalle(NEUF_HEURES, NEUF_HEURES.plusSeconds(3600));

    private static CompetenceDIntervenant competence(String intervenant, IdentifiantValeur quoi, LocalDate jusquau) {
        return new CompetenceDIntervenant(ICI, intervenant, quoi, "pilote", MAINTENANT, Optional.ofNullable(jusquau));
    }

    private static List<Conflit> controler(Set<IdentifiantValeur> valides, Set<IdentifiantValeur> echues,
                                           RegleDesConflits regle) {
        DisponibiliteEffective disponible = new DisponibiliteEffective("inf.a", VISITE, List.of(VISITE),
                List.of(VISITE), List.of());
        return ControleDeLAssignation.controler(new Situation("inf.a", VISITE, List.of(), disponible, valides,
                Set.of(PERMIS), true, Effectif.seul(), echues), regle);
    }

    @Test
    @DisplayName("la date de validité est incluse; sans date, la compétence ne s'échoit pas; null vaut sans date")
    void validite() {
        CompetenceDIntervenant jusquau24 = competence("inf.a", PERMIS, LocalDate.of(2026, 11, 24));
        assertThat(jusquau24.estValideLe(LocalDate.of(2026, 11, 24))).isTrue();
        assertThat(jusquau24.estValideLe(LocalDate.of(2026, 11, 25))).isFalse();
        assertThat(competence("inf.a", PERMIS, null).estValideLe(LocalDate.of(2099, 1, 1))).isTrue();
        assertThat(new CompetenceDIntervenant(ICI, "inf.a", PERMIS, "p", MAINTENANT, null).valideJusquau()).isEmpty();
        assertThat(new CompetenceDIntervenant(ICI, "inf.a", PERMIS, "p", MAINTENANT).valideJusquau()).isEmpty();
    }

    @Test
    @DisplayName("échue au jour de l'occurrence : COMPETENCE_ECHUE, avertissement par défaut, jamais manquante")
    void echueAvertit() {
        assertThat(controler(Set.of(), Set.of(PERMIS), RegleDesConflits.parDefaut())).singleElement()
                .satisfies(conflit -> {
                    assertThat(conflit.nature()).isEqualTo(NatureDeConflit.COMPETENCE_ECHUE);
                    assertThat(conflit.gravite()).isEqualTo(GraviteDeConflit.AVERTISSEMENT);
                    assertThat(conflit.competences()).containsExactly(PERMIS);
                });
        assertThat(NatureDeConflit.COMPETENCE_ECHUE.parametre()).isEqualTo("conflitCompetenceEchue");
    }

    @Test
    @DisplayName("la règle de l'établissement peut la bloquer; une échue non requise ne lève rien")
    void echueBloqueeSelonLaRegle() {
        RegleDesConflits bloquante = new RegleDesConflits(Map.of(NatureDeConflit.COMPETENCE_ECHUE,
                GraviteDeConflit.BLOCAGE));
        assertThat(controler(Set.of(), Set.of(PERMIS), bloquante)).singleElement()
                .satisfies(conflit -> assertThat(conflit.estBloquant()).isTrue());
        assertThat(controler(Set.of(PERMIS), Set.of(RCR), RegleDesConflits.parDefaut())).isEmpty();
        assertThat(controler(Set.of(), Set.of(RCR), RegleDesConflits.parDefaut())).singleElement()
                .satisfies(conflit -> assertThat(conflit.nature()).isEqualTo(NatureDeConflit.COMPETENCE_MANQUANTE));
    }

    @Test
    @DisplayName("une situation sans échues les tient pour vides")
    void situationSansEchues() {
        DisponibiliteEffective disponible = new DisponibiliteEffective("inf.a", VISITE, List.of(VISITE),
                List.of(VISITE), List.of());
        assertThat(new Situation("inf.a", VISITE, List.of(), disponible, Set.of(), Set.of(), true, null, null)
                .echues()).isEmpty();
        assertThat(new Situation("inf.a", VISITE, List.of(), disponible, Set.of(), Set.of(), true, null, null, null)
                .travail().regles().sontVides()).as("sans temps de travail : aucune règle").isTrue();
    }

    @Test
    @DisplayName("le relevé : échues et à échoir dans l'horizon, par date; ni lointaines ni sans date")
    void releve() {
        List<EcheanceDeCompetence> releve = EcheancesDesCompetences.releve(List.of(
                competence("inf.b", PERMIS, LocalDate.of(2027, 3, 1)),
                competence("inf.b", RCR, LocalDate.of(2026, 12, 10)),
                competence("inf.a", PERMIS, null),
                competence("inf.a", RCR, LocalDate.of(2026, 11, 20)),
                competence("inf.c", RCR, LocalDate.of(2026, 12, 10)),
                competence("inf.c", PERMIS, AUJOURD_HUI.plusDays(30))), AUJOURD_HUI, 30);
        assertThat(releve).extracting(echeance -> echeance.competence().intervenant(), EcheanceDeCompetence::etat,
                EcheanceDeCompetence::jours).containsExactly(
                org.assertj.core.groups.Tuple.tuple("inf.a", EtatDEcheance.ECHUE, -3L),
                org.assertj.core.groups.Tuple.tuple("inf.b", EtatDEcheance.A_ECHOIR, 17L),
                org.assertj.core.groups.Tuple.tuple("inf.c", EtatDEcheance.A_ECHOIR, 17L),
                org.assertj.core.groups.Tuple.tuple("inf.c", EtatDEcheance.A_ECHOIR, 30L));
        assertThat(EcheancesDesCompetences.releve(List.of(competence("inf.a", RCR, AUJOURD_HUI)), AUJOURD_HUI, 1))
                .singleElement().satisfies(echeance -> {
                    assertThat(echeance.etat()).as("valide aujourd'hui encore").isEqualTo(EtatDEcheance.A_ECHOIR);
                    assertThat(echeance.jours()).isZero();
                });
    }

    @Test
    @DisplayName("l'horizon du relevé est borné")
    void horizonBorne() {
        assertThat(EcheancesDesCompetences.releve(List.of(), AUJOURD_HUI, 365)).isEmpty();
        assertThatThrownBy(() -> EcheancesDesCompetences.releve(List.of(), AUJOURD_HUI, 0))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("entre 1 et 365 jours");
        assertThatThrownBy(() -> EcheancesDesCompetences.releve(List.of(), AUJOURD_HUI, 366))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("par défaut, le port lit les compétences de chacun, une liste vide pour qui n'en a pas")
    void reconnuesDeChacunParDefaut() {
        CompetenceDIntervenant permis = competence("inf.a", PERMIS, null);
        DepotCompetencesDesIntervenants depot = new DepotCompetencesDesIntervenants() {
            @Override
            public List<CompetenceDIntervenant> de(ContexteAutorisation contexte, String intervenant) {
                return intervenant.equals("inf.a") ? List.of(permis) : List.of();
            }

            @Override
            public Map<String, Set<IdentifiantValeur>> deChacun(ContexteAutorisation contexte,
                                                                Collection<String> intervenants) {
                return Map.of();
            }

            @Override
            public List<CompetenceDIntervenant> echeantAuPlusTard(ContexteAutorisation contexte, LocalDate limite) {
                return List.of();
            }

            @Override
            public void attribuer(CompetenceDIntervenant competence) {
                // Sans objet pour cet essai de la lecture par défaut.
            }

            @Override
            public boolean retirer(ContexteAutorisation contexte, String intervenant, IdentifiantValeur competence) {
                return false;
            }
        };
        assertThat(depot.reconnuesDeChacun(ContexteAutorisation.systeme(ICI), List.of("inf.a", "inf.b")))
                .containsEntry("inf.a", List.of(permis)).containsEntry("inf.b", List.of());
    }
}
