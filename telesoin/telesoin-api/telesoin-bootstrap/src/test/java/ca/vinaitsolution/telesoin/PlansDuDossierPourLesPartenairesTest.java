package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.plan.PlansOuvertsAuxPartenaires;
import ca.vinaitsolution.telesoin.application.plan.PlansOuvertsAuxPartenaires.PlanLu;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.ContenuDuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.ElementDuContenu;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * L'adaptateur des plans pour les partenaires (ADR-0178) : seuls des identifiants et des textes passent, les partenaires
 * responsables d'un élément sont nommés à part, et rien ne se lit si le dossier de santé n'est pas actif.
 */
@DisplayName("Plans du dossier offerts aux partenaires (addenda 1, Q18; ADR-0178)")
class PlansDuDossierPourLesPartenairesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final LocalDate AUJOURDHUI = LocalDate.of(2027, 3, 10);

    private final PlansOuvertsAuxPartenaires plans = mock(PlansOuvertsAuxPartenaires.class);
    private final GardeDesModules garde = mock(GardeDesModules.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("inf.tremblay", ICI, Set.of(), Set.of());
    private final PlansDuDossierPourLesPartenaires adaptateur = new PlansDuDossierPourLesPartenaires(plans, garde);
    private final IdentifiantUsager louise = new IdentifiantUsager(UUID.randomUUID());

    private PlanLu psi(LocalDate enVigueurLe) {
        IdentifiantValeur type = new IdentifiantValeur(UUID.randomUUID());
        TypeDePlan psi = new TypeDePlan(type, "Plan de services individualisé (PSI)", true,
                new TypeDePlan.Caracteres(true, true, Optional.empty()));
        ElementDuPlan hygiene = new ElementDuPlan(UUID.randomUUID(), new ElementDuPlan.Intention("Autonomie",
                Optional.empty(), "Hygiène assurée", "Bain deux fois par semaine"),
                List.of(Responsable.partenaire("EÉSAD de la Côte"), Responsable.intervenant("inf.tremblay",
                        "Julie Tremblay")), new ElementDuPlan.Suivi(Optional.of(AUJOURDHUI.plusMonths(3)),
                new ElementDuPlan.Resultats(Optional.of("Bain sans aide"), Optional.empty()), EtatDeLElement.ACTIF,
                Optional.empty()));
        PlanDIntervention plan = PlanDIntervention.ouvrir(new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), ICI,
                        louise, new PlanDIntervention.Designation(type, "PSI de Louise", Optional.empty())), psi,
                new PlanDIntervention.Contenu(enVigueurLe, null, List.of(hygiene)),
                new PlanDIntervention.Auteur("inf.tremblay", Instant.parse("2027-03-01T15:00:00Z")));
        return new PlanLu(plan, psi, AUJOURDHUI);
    }

    @Test
    @DisplayName("décrit le plan et en rend la version en vigueur, partenaires responsables nommés à part")
    void lecture() {
        PlanLu lu = psi(AUJOURDHUI.minusDays(9));
        UUID plan = lu.plan().identifiant();
        when(garde.estActif(contexte, PlansDuDossierPourLesPartenaires.DOSSIER_SANTE)).thenReturn(true);
        when(plans.aGerer(contexte, louise, plan)).thenReturn(Optional.of(lu));
        when(plans.aConsulter(contexte, louise, plan)).thenReturn(Optional.of(lu));
        when(plans.pourLePortail(contexte, louise, plan)).thenReturn(Optional.of(lu));
        when(plans.plansLisibles(contexte, louise)).thenReturn(true);

        assertThat(adaptateur.aGerer(contexte, louise, plan)).hasValueSatisfying(decrit -> {
            assertThat(decrit.plan()).isEqualTo(plan);
            assertThat(decrit.usager()).isEqualTo(louise);
            assertThat(decrit.type()).isEqualTo("Plan de services individualisé (PSI)");
            assertThat(decrit.titre()).isEqualTo("PSI de Louise");
            assertThat(decrit.admetDesPartenaires()).isTrue();
        });
        assertThat(adaptateur.aConsulter(contexte, louise, plan)).isPresent();
        assertThat(adaptateur.decrit(contexte, louise, plan)).isPresent();
        assertThat(adaptateur.plansLisibles(contexte, louise)).isTrue();
        ContenuDuPlan contenu = adaptateur.enVigueur(contexte, louise, plan).orElseThrow();
        assertThat(contenu.version()).isEqualTo(1);
        assertThat(contenu.enVigueurLe()).isEqualTo(AUJOURDHUI.minusDays(9));
        ElementDuContenu element = contenu.elements().getFirst();
        assertThat(element.objectif()).isEqualTo("Hygiène assurée");
        assertThat(element.problematique()).isEqualTo("Autonomie");
        assertThat(element.moyens()).isEqualTo("Bain deux fois par semaine");
        assertThat(element.porteurs().responsables()).containsExactly("Partenaire : EÉSAD de la Côte",
                "Intervenant : Julie Tremblay");
        assertThat(element.porteurs().partenaires()).containsExactly("EÉSAD de la Côte");
        assertThat(element.avancement().etat()).isEqualTo("Actif");
        assertThat(element.avancement().echeance()).contains(AUJOURDHUI.plusMonths(3));
        assertThat(element.avancement().resultatAttendu()).contains("Bain sans aide");
    }

    @Test
    @DisplayName("une version à venir n'est pas en vigueur : rien ne se lit encore")
    void aVenir() {
        PlanLu lu = psi(AUJOURDHUI.plusDays(1));
        when(garde.estActif(contexte, PlansDuDossierPourLesPartenaires.DOSSIER_SANTE)).thenReturn(true);
        when(plans.pourLePortail(contexte, louise, lu.plan().identifiant())).thenReturn(Optional.of(lu));

        assertThat(adaptateur.enVigueur(contexte, louise, lu.plan().identifiant())).isEmpty();
    }

    @Test
    @DisplayName("sans le dossier de santé actif, aucun plan n'est connu des partenaires")
    void dossierInactif() {
        UUID plan = UUID.randomUUID();
        when(garde.estActif(contexte, PlansDuDossierPourLesPartenaires.DOSSIER_SANTE)).thenReturn(false);

        assertThat(adaptateur.aGerer(contexte, louise, plan)).isEmpty();
        assertThat(adaptateur.aConsulter(contexte, louise, plan)).isEmpty();
        assertThat(adaptateur.decrit(contexte, louise, plan)).isEmpty();
        assertThat(adaptateur.enVigueur(contexte, louise, plan)).isEmpty();
        assertThat(adaptateur.plansLisibles(contexte, louise)).isFalse();
        verifyNoInteractions(plans);
    }
}
