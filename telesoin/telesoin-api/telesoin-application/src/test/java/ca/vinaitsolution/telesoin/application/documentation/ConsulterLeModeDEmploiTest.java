package ca.vinaitsolution.telesoin.application.documentation;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.documentation.RattachementDAide;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("FONC-S10 — mode d'emploi servi par module actif et par écran ouvert")
class ConsulterLeModeDEmploiTest {

    private static final Clock HORLOGE =
            Clock.fixed(Instant.parse("2027-03-17T15:00:00Z"), ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final CleDeModule PLATEFORME = new CleDeModule("plateforme");
    private static final CleDeModule EDUCATION = new CleDeModule("education");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
            DescripteurDeModule.declarer("education", "1", Set.of("plateforme"), Set.of("education"),
                    false)));

    private static final PlanDeNavigation PLAN = PlanDeNavigation.constituer(CATALOGUE, List.of(
            EcranDeNavigation.web("/journal", "plateforme", Role.ROLE_TS_PILOTAGE),
            EcranDeNavigation.web("/fiches", "education", Role.ROLE_TS_PILOTAGE),
            EcranDeNavigation.mobile("fiches", "education", Role.ROLE_TS_USAGER)));

    private static final ArticleDAide JOURNAL = article(
            RattachementDAide.aLEcran(PLATEFORME, Surface.WEB, "/journal"), "Journal des accès");
    private static final ArticleDAide FICHES_WEB = article(
            RattachementDAide.aLEcran(EDUCATION, Surface.WEB, "/fiches"), "Fiches");
    private static final ArticleDAide FICHES_MOBILE = article(
            RattachementDAide.aLEcran(EDUCATION, Surface.MOBILE, "fiches"), "Mes fiches");
    private static final ArticleDAide QUESTION_SOCLE = article(
            RattachementDAide.auModule(PLATEFORME), "Pourquoi un écran m'est-il refusé ?");
    private static final ArticleDAide PARCOURS_EDUCATION = article(
            RattachementDAide.auModule(EDUCATION), "Remettre une fiche");

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");
    private static final ArticleDAide JOURNAL_EN = new ArticleDAide(JOURNAL.rattachement(),
            new SectionDAide("Log", "Everyone", List.of(), "Log content"), ANGLAIS);

    private final Map<IdentifiantEtablissement, ModulesDuTenant> etats = new HashMap<>();
    private final DepotModulesDuTenant depot = new DepotModulesDuTenant() {
        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return etats.getOrDefault(etablissement, ModulesDuTenant.aucun(etablissement));
        }

        @Override
        public void enregistrer(ModulesDuTenant modules) {
            etats.put(modules.etablissement(), modules);
        }
    };

    private final ConsulterLeModeDEmploi consulter = new ConsulterLeModeDEmploi(
            langue -> langue.equals(ANGLAIS) ? List.of(JOURNAL_EN, QUESTION_SOCLE)
                    : List.of(JOURNAL, FICHES_WEB, FICHES_MOBILE, QUESTION_SOCLE, PARCOURS_EDUCATION),
            PLAN, new GardeDesModules(CATALOGUE, depot, vise -> HORLOGE));

    private static ArticleDAide article(RattachementDAide rattachement, String titre) {
        return new ArticleDAide(rattachement,
                new SectionDAide(titre, "Tout le monde", List.of(), "Contenu de " + titre));
    }

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("essai", GIM, Set.of(), EnumSet.of(role));
    }

    private void activerLEducation() {
        depot.enregistrer(ModulesDuTenant.aucun(GIM)
                .activer(EDUCATION, LocalDate.parse("2027-03-01"), CATALOGUE));
    }

    @Test
    @DisplayName("sans module activé, seules les sections du socle sont servies")
    void socleSeul() {
        assertThat(consulter.executer(en(Role.ROLE_TS_PILOTAGE)))
                .containsExactly(JOURNAL, QUESTION_SOCLE);
    }

    @Test
    @DisplayName("un module activé ajoute ses sections, mais seulement pour les écrans ouverts")
    void moduleActif() {
        activerLEducation();

        assertThat(consulter.executer(en(Role.ROLE_TS_PILOTAGE)))
                .containsExactly(JOURNAL, FICHES_WEB, QUESTION_SOCLE, PARCOURS_EDUCATION);
        assertThat(consulter.executer(en(Role.ROLE_TS_USAGER)))
                .containsExactly(FICHES_MOBILE, QUESTION_SOCLE, PARCOURS_EDUCATION);
    }

    @Test
    @DisplayName("la garde lit l'état de l'établissement une seule fois pour tout un filtre")
    void modulesOffertsLusUneFois() {
        activerLEducation();
        var offert = new GardeDesModules(CATALOGUE, depot, vise -> HORLOGE)
                .modulesOfferts(en(Role.ROLE_TS_USAGER));
        etats.clear();

        assertThat(offert.test(EDUCATION)).isTrue();
        assertThat(offert.test(PLATEFORME)).isTrue();
    }

    @Test
    @DisplayName("critère 1.2 (ADR-0122) — la langue choisie change la rédaction, non le filtre")
    void dansLaLangueChoisie() {
        assertThat(consulter.executer(en(Role.ROLE_TS_PILOTAGE), ANGLAIS)).containsExactly(JOURNAL_EN, QUESTION_SOCLE);
        assertThat(consulter.executer(en(Role.ROLE_TS_PILOTAGE), LangueDeLibelle.FRANCAIS))
                .containsExactly(JOURNAL, QUESTION_SOCLE);
    }
}
