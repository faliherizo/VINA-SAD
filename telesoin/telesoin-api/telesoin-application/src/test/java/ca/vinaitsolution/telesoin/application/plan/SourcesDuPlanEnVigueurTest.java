package ca.vinaitsolution.telesoin.application.plan;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.PlansDInterventionEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteeHorsEquipeDEssai;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le plan en vigueur préremplit les formulaires, pour qui peut le consulter (critère 4.4, US-614, ADR-0217). */
@DisplayName("Sources du plan en vigueur (US-614)")
class SourcesDuPlanEnVigueurTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation INF = new ContexteAutorisation("inf.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ContexteAutorisation SANS_LES_PLANS = new ContexteAutorisation("inf.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT), Set.of("questionnaires.formulaires.remplir"));
    private static final Instant ENREGISTREE = Instant.parse("2026-12-01T15:00:00Z");
    private static final Instant MAINTENANT = Instant.parse("2026-12-11T15:00:00Z");
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT,
            ZoneId.of("America/Toronto"));
    private static final Set<String> LES_DEUX = Set.of(SourcesDuPlanEnVigueur.PROBLEMATIQUES,
            SourcesDuPlanEnVigueur.OBJECTIFS);

    private final IdentifiantUsager rita = new IdentifiantUsager(UUID.randomUUID());
    private final PlansDInterventionEnMemoire plans = new PlansDInterventionEnMemoire();
    private final PorteeHorsEquipeDEssai portee = new PorteeHorsEquipeDEssai();
    private final SourcesDuPlanEnVigueur sources = new SourcesDuPlanEnVigueur(plans, portee, CALENDRIER);

    private static ElementDuPlan actif(String problematique, String objectif) {
        return new ElementDuPlan(UUID.randomUUID(), new ElementDuPlan.Intention(problematique, Optional.empty(),
                objectif, "Visites"), List.of(Responsable.intervenant("inf.roy", "Julie Roy")),
                new ElementDuPlan.Suivi(Optional.empty(), null, EtatDeLElement.ACTIF, Optional.empty()));
    }

    private void ouvrir(ElementDuPlan... elements) {
        plans.ouvrir(PlanDIntervention.reconstituer(new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), ICI, rita,
                new PlanDIntervention.Designation(new IdentifiantValeur(UUID.randomUUID()), "PII", null)),
                List.of(new VersionDuPlan(1, new VersionDuPlan.Enregistrement(LocalDate.of(2026, 12, 1), "inf.roy",
                        ENREGISTREE), Optional.empty(), List.of(elements)))));
    }

    @Test
    @DisplayName("problématiques et objectifs actifs, une ligne chacun, datés de l'enregistrement de la version")
    void enVigueur() {
        ouvrir(actif("Risque de chute", "Se déplacer sans chute"), actif("Douleur", "Douleur sous 4 sur 10"));

        Map<String, OrigineDuPreremplissage> lues = sources.lire(INF, rita, LES_DEUX, MAINTENANT);

        assertThat(lues.get(SourcesDuPlanEnVigueur.PROBLEMATIQUES).valeurLue()).isEqualTo("Risque de chute\nDouleur");
        assertThat(lues.get(SourcesDuPlanEnVigueur.OBJECTIFS).valeurLue())
                .isEqualTo("Se déplacer sans chute\nDouleur sous 4 sur 10");
        assertThat(lues.get(SourcesDuPlanEnVigueur.OBJECTIFS).dateDeLaDonnee()).isEqualTo(ENREGISTREE);
        assertThat(sources.lire(INF, rita, Set.of(SourcesDuPlanEnVigueur.OBJECTIFS), MAINTENANT))
                .containsOnlyKeys(SourcesDuPlanEnVigueur.OBJECTIFS);
    }

    @Test
    @DisplayName("sans la permission de consulter les plans, ou hors de sa portée d'équipe, la source reste muette")
    void refusParDefaut() {
        ouvrir(actif("Risque de chute", "Se déplacer sans chute"));

        assertThat(sources.lire(SANS_LES_PLANS, rita, LES_DEUX, MAINTENANT)).isEmpty();
        assertThat(portee.permissionsVerifiees).isEmpty();
        portee.horsDeLaPortee.add(rita);
        assertThat(sources.lire(INF, rita, LES_DEUX, MAINTENANT)).isEmpty();
        assertThat(portee.permissionsVerifiees).containsExactly("dossier-sante.plans.consulter");
    }

    @Test
    @DisplayName("sans plan en vigueur, ou sans source de la famille demandée, rien")
    void rien() {
        assertThat(sources.lire(INF, rita, LES_DEUX, MAINTENANT)).isEmpty();
        ouvrir(actif("Risque de chute", "Se déplacer sans chute"));
        assertThat(sources.lire(INF, rita, Set.of("USAGER.NOM"), MAINTENANT)).isEmpty();
        assertThat(sources.declarees()).hasSize(2);
    }
}
