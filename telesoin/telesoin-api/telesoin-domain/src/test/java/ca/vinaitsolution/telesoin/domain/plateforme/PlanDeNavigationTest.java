package ca.vinaitsolution.telesoin.domain.plateforme;

import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INTERVENANT;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PILOTAGE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_USAGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Plan de navigation (US-105)")
class PlanDeNavigationTest {

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
            DescripteurDeModule.declarer("education", "1", Set.of("plateforme"), Set.of("education"), false)));

    private static final PlanDeNavigation PLAN = PlanDeNavigation.constituer(CATALOGUE, List.of(
            EcranDeNavigation.web("/journal", "plateforme", ROLE_TS_PILOTAGE),
            EcranDeNavigation.web("/fiches", "education", ROLE_TS_PILOTAGE, ROLE_TS_INTERVENANT),
            EcranDeNavigation.mobile("fiches", "education", ROLE_TS_USAGER)));

    private static List<String> chemins(List<EcranDeNavigation> ecrans) {
        return ecrans.stream().map(EcranDeNavigation::chemin).toList();
    }

    @Test
    @DisplayName("ne propose que les écrans de la surface, ouverts aux rôles, dont le module est offert")
    void filtre() {
        assertThat(chemins(PLAN.ouverts(Surface.WEB, EnumSet.of(ROLE_TS_PILOTAGE), cle -> true)))
                .containsExactly("/journal", "/fiches");
        assertThat(chemins(PLAN.ouverts(Surface.WEB, EnumSet.of(ROLE_TS_INTERVENANT), cle -> true)))
                .containsExactly("/fiches");
        assertThat(chemins(PLAN.ouverts(Surface.WEB, EnumSet.of(ROLE_TS_PILOTAGE),
                cle -> !cle.valeur().equals("education"))))
                .containsExactly("/journal");
        assertThat(chemins(PLAN.ouverts(Surface.MOBILE, EnumSet.of(ROLE_TS_USAGER), cle -> true)))
                .containsExactly("fiches");
        assertThat(PLAN.ouverts(Surface.WEB, EnumSet.noneOf(Role.class), cle -> true)).isEmpty();
    }

    @Test
    @DisplayName("refuse un écran d'un module inconnu, ou déclaré deux fois sur la même surface")
    void refus() {
        assertThatThrownBy(() -> PlanDeNavigation.constituer(CATALOGUE, List.of(
                EcranDeNavigation.web("/visites", "sad-planification", ROLE_TS_PILOTAGE))))
                .isInstanceOf(EcranInvalide.class)
                .hasMessageContaining("module inconnu « sad-planification »");
        assertThatThrownBy(() -> PlanDeNavigation.constituer(CATALOGUE, List.of(
                EcranDeNavigation.web("/journal", "plateforme", ROLE_TS_PILOTAGE),
                EcranDeNavigation.web("/journal", "education", ROLE_TS_PILOTAGE))))
                .isInstanceOf(EcranInvalide.class)
                .hasMessageContaining("déclaré deux fois");
    }

    @Test
    @DisplayName("DYN-09 : par personne, l'écran ouvert par permission suit les permissions résolues")
    void parPersonne() {
        PlanDeNavigation plan = PlanDeNavigation.constituer(CATALOGUE, List.of(
                EcranDeNavigation.web("/journal", "plateforme", ROLE_TS_PILOTAGE)
                        .ouvertPar("plateforme.journal.consulter"),
                EcranDeNavigation.web("/fiches", "education", ROLE_TS_PILOTAGE),
                EcranDeNavigation.mobile("fiches", "education", ROLE_TS_USAGER)));
        ContexteAutorisation personnalise = new ContexteAutorisation("p", new IdentifiantEtablissement("SQ-CN"),
                Set.of(), Set.of(ROLE_TS_INTERVENANT)).avecPermissions(Set.of("plateforme.journal.consulter"));

        assertThat(chemins(plan.ouverts(Surface.WEB, personnalise, cle -> true))).containsExactly("/journal");
        assertThat(plan.ouverts(Surface.WEB, personnalise, cle -> !cle.valeur().equals("plateforme"))).isEmpty();
        assertThat(plan.ouverts(Surface.MOBILE, personnalise, cle -> true)).isEmpty();
    }

    @Test
    @DisplayName("un même chemin peut exister sur le web et sur mobile")
    void memeCheminDeuxSurfaces() {
        PlanDeNavigation plan = PlanDeNavigation.constituer(CATALOGUE, List.of(
                EcranDeNavigation.web("/fiches", "education", ROLE_TS_USAGER),
                new EcranDeNavigation(Surface.MOBILE, "/fiches", new CleDeModule("education"),
                        Set.of(ROLE_TS_USAGER))));
        assertThat(plan.ouverts(Surface.MOBILE, EnumSet.of(ROLE_TS_USAGER), cle -> true)).hasSize(1);
    }
}
