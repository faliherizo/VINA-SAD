package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.CiblageDuTypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotCiblagesDesTypesDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EntreeDeRegistre;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.RegistresDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports des plans d'intervention et du ciblage de leurs types (critères 4.2, 4.9 et 5.12; ADR-0142,
 * ADR-0229), joué sur chaque SGBD : un plan se relit à l'identique, éléments, responsables, gabarit et inscriptions
 * compris; deux révisions au même numéro ne passent pas toutes deux; la dernière version seule dit à qui le plan est
 * confié; la définition la plus récente d'un ciblage fait foi; rien ne franchit l'établissement.
 */
public interface ContratDesPlansDIntervention extends DocumentationCliniqueDuContratJpa {

    String INTERVENANTE = "inf.roy";
    LocalDate JOUR = LocalDate.of(2026, 11, 2);

    DepotPlansDIntervention depotDesPlans();

    DepotCiblagesDesTypesDePlan depotDesCiblages();

    private DepotPlansDIntervention plans() {
        return sousLaPortee(DepotPlansDIntervention.class, depotDesPlans());
    }

    private DepotCiblagesDesTypesDePlan ciblages() {
        return sousLaPortee(DepotCiblagesDesTypesDePlan.class, depotDesCiblages());
    }

    private static ElementDuPlan element(String objectif, EtatDeLElement etat, Responsable... responsables) {
        return new ElementDuPlan(UUID.randomUUID(), new ElementDuPlan.Intention("Risque de chute",
                Optional.of(UUID.randomUUID()), objectif, "Exercices d'équilibre"), List.of(responsables),
                new ElementDuPlan.Suivi(Optional.of(JOUR.plusMonths(3)), new ElementDuPlan.Resultats(
                        Optional.of("Aucune chute"), Optional.empty()), etat,
                        etat == EtatDeLElement.CESSE ? Optional.of("Hospitalisation") : Optional.empty()));
    }

    private static VersionDuPlan version(int numero, RegistresDeLaVersion registres, ElementDuPlan... elements) {
        return new VersionDuPlan(numero, new VersionDuPlan.Enregistrement(JOUR.plusDays(numero), INTERVENANTE,
                a(numero)), numero == 1 ? Optional.empty() : Optional.of("Révision " + numero), List.of(elements),
                registres);
    }

    private static VersionDuPlan version(int numero, ElementDuPlan... elements) {
        return version(numero, RegistresDeLaVersion.AUCUN, elements);
    }

    private PlanDIntervention ouvert(IdentifiantEtablissement ici, IdentifiantUsager usager, VersionDuPlan premiere) {
        PlanDIntervention plan = PlanDIntervention.reconstituer(new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(),
                ici, usager, new PlanDIntervention.Designation(valeurDeReferentiel(ici, "type-de-plan", null),
                "Plan de soins", Optional.of(UUID.randomUUID()))), List.of(premiere));
        plans().ouvrir(plan);
        return plan;
    }

    private static RegistresDeLaVersion registres() {
        return new RegistresDeLaVersion(Optional.of(new ReferenceDeGabarit("pti", 2)), List.of(
                new EntreeDeRegistre(UUID.randomUUID(), "constats", 1, new EntreeDeRegistre.Visa(JOUR, "M.R."),
                        Map.of("probleme", "Plaie au talon", "heure", "09:30"), Optional.of(
                        new EntreeDeRegistre.Visa(JOUR.plusDays(4), "J.T."))),
                new EntreeDeRegistre(UUID.randomUUID(), "constats", 2, new EntreeDeRegistre.Visa(JOUR, "M.R."),
                        Map.of("probleme", "Douleur"), Optional.empty())));
    }

    private static IdentifiantUsager usager() {
        return new IdentifiantUsager(UUID.randomUUID());
    }

    @Test
    @DisplayName("plans : relu à l'identique — éléments, responsables, gabarit cité, inscriptions et versions")
    default void planReluALIdentique() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = usager();
        PlanDIntervention plan = ouvert(ici, usager, version(1, registres(), element("Marcher seule",
                EtatDeLElement.ACTIF, Responsable.intervenant(INTERVENANTE, "Marie Roy"),
                Responsable.equipe(UUID.randomUUID(), "Équipe SAD"), Responsable.partenaire("Popote roulante")),
                element("Sortir chaque jour", EtatDeLElement.CESSE)));
        VersionDuPlan revision = version(2, element("Marcher avec aide", EtatDeLElement.ACTIF));
        plans().ajouterVersion(plan, revision);

        PlanDIntervention relu = plans().parIdentifiant(ici, plan.identifiant()).orElseThrow();

        assertThat(relu.entete()).isEqualTo(plan.entete());
        assertThat(relu.versions()).containsExactly(plan.premiere(), revision);
        assertThat(plans().deLUsager(ici, usager)).extracting(PlanDIntervention::identifiant)
                .containsExactly(plan.identifiant());
        assertThat(plans().deLUsager(ici, usager())).isEmpty();
        assertThat(plans().parIdentifiant(ici, UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("plans : deux révisions au même numéro — la seconde est refusée, le plan reste cohérent")
    default void revisionsConcurrentes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        PlanDIntervention plan = ouvert(ici, usager(), version(1, element("Marcher", EtatDeLElement.ACTIF)));
        VersionDuPlan premiere = version(2, element("Marcher seule", EtatDeLElement.ACTIF));
        plans().ajouterVersion(plan, premiere);

        assertThatThrownBy(() -> plans().ajouterVersion(plan, version(2, element("Courir", EtatDeLElement.ACTIF))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Une autre version de ce plan");
        assertThat(plans().parIdentifiant(ici, plan.identifiant()).orElseThrow().versions())
                .containsExactly(plan.premiere(), premiere);
    }

    @Test
    @DisplayName("plans : confiés à un compte — sa dernière version seule, un élément actif, chaque usager une fois")
    default void usagersConfiesA() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Responsable roy = Responsable.intervenant(INTERVENANTE, "Marie Roy");
        IdentifiantUsager confie = usager();
        ouvert(ici, confie, version(1, element("Marcher", EtatDeLElement.ACTIF, roy)));
        ouvert(ici, confie, version(1, element("Manger", EtatDeLElement.ACTIF, roy)));
        IdentifiantUsager passe = usager();
        PlanDIntervention transfere = ouvert(ici, passe, version(1, element("Marcher", EtatDeLElement.ACTIF, roy)));
        plans().ajouterVersion(transfere, version(2, element("Marcher", EtatDeLElement.ACTIF,
                Responsable.intervenant("inf.tremblay", "Julie Tremblay"))));
        ouvert(ici, usager(), version(1, element("Sortir", EtatDeLElement.CESSE, roy)));
        ouvert(ici, usager(), version(1, element("Sortir", EtatDeLElement.ACTIF,
                Responsable.equipe(UUID.randomUUID(), INTERVENANTE))));

        List<IdentifiantUsager> confies = plans().usagersConfiesA(ici, INTERVENANTE);

        assertThat(confies).containsExactly(confie);
        assertThat(plans().usagersConfiesA(ici, INTERVENANTE)).as("ordre stable").isEqualTo(confies);
        assertThat(plans().usagersConfiesA(ici, "inf.tremblay")).containsExactly(passe);
        assertThat(plans().usagersConfiesA(etablissementNeuf(), INTERVENANTE)).isEmpty();
    }

    @Test
    @DisplayName("ciblages : la définition la plus récente de chaque type fait foi, ses codes compris")
    default void ciblagesEnVigueur() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur pti = valeurDeReferentiel(ici, "type-de-plan", null);
        IdentifiantValeur psi = valeurDeReferentiel(ici, "type-de-plan", null);
        ciblages().definir(ciblage(ici, pti, new Applicabilite(Set.of("INF"), Set.of(), Set.of(), Set.of(),
                Set.of(), Set.of()), 0));
        Applicabilite retenue = new Applicabilite(Set.of("INF", "TS"), Set.of("intervenant"), Set.of("SAD"),
                Set.of("PALV"), Set.of("EST"), Set.of("DOMICILE"));
        ciblages().definir(ciblage(ici, pti, retenue, 5));
        ciblages().definir(ciblage(ici, psi, Applicabilite.UNIVERSELLE, 1));

        assertThat(ciblages().enVigueur(ici)).containsExactlyInAnyOrder(ciblage(ici, pti, retenue, 5),
                ciblage(ici, psi, Applicabilite.UNIVERSELLE, 1));
        assertThat(ciblages().enVigueur(etablissementNeuf())).isEmpty();
    }

    private static CiblageDuTypeDePlan ciblage(IdentifiantEtablissement ici, IdentifiantValeur type,
                                               Applicabilite applicabilite, int minutes) {
        return new CiblageDuTypeDePlan(ici, type, applicabilite, Optional.of(new SignatureDeVersion("pilote",
                a(minutes))));
    }

    @Test
    @DisplayName("plans et ciblages : rien ne franchit l'établissement")
    default void rienNeFranchitLEtablissement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager usager = usager();
        PlanDIntervention plan = ouvert(ici, usager, version(1, element("Marcher", EtatDeLElement.ACTIF,
                Responsable.intervenant(INTERVENANTE, "Marie Roy"))));
        ciblages().definir(ciblage(ici, valeurDeReferentiel(ici, "type-de-plan", null), Applicabilite.UNIVERSELLE,
                0));

        assertThat(plans().parIdentifiant(ailleurs, plan.identifiant())).isEmpty();
        assertThat(plans().deLUsager(ailleurs, usager)).isEmpty();
        assertThat(plans().usagersConfiesA(ailleurs, INTERVENANTE)).isEmpty();
        assertThat(ciblages().enVigueur(ailleurs)).isEmpty();
    }
}
