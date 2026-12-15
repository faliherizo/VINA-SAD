package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.FonctionnaliteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.ManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationDuManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationVhpImpossible;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.SectionVhp;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Manifeste du module SAD, dérivé de ce que Télésoin déclare (US-639)")
class PublierLeManifesteVhpTest {

    private static final CatalogueDesModules MODULES = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1.0", Set.of(), Set.of("plateforme"), true)
                    .avecPermissions("roles.gerer", "modules.gerer"),
            DescripteurDeModule.declarer("dossier-sante", "1.0", Set.of(), Set.of("dossier"), false)
                    .avecPermissions("plans.modeles.configurer", "plans.lire")
                    .avecFonctionnalites("messagerieUsager")));

    private static final PlanDeNavigation ECRANS = PlanDeNavigation.constituer(MODULES, List.of(
            EcranDeNavigation.web("/administration/roles", "plateforme", Role.ROLE_TS_ADMINISTRATION)
                    .ouvertPar("plateforme.roles.gerer"),
            EcranDeNavigation.web("/plans", "dossier-sante", Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_PILOTAGE)
                    .ouvertPar("dossier-sante.plans.modeles.configurer"),
            EcranDeNavigation.web("/sans-permission", "plateforme", Role.ROLE_TS_ADMINISTRATION),
            EcranDeNavigation.web("/exploitation", "plateforme", Role.ROLE_TS_ADMINISTRATION)
                    .ouvertPar("plateforme.modules.gerer"),
            EcranDeNavigation.web("/suivi", "dossier-sante", Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_INTERVENANT)
                    .ouvertPar("dossier-sante.plans.lire"),
            EcranDeNavigation.web("/tournee", "dossier-sante", Role.ROLE_TS_INTERVENANT),
            EcranDeNavigation.mobile("reglages", "plateforme", Role.ROLE_TS_ADMINISTRATION)
                    .ouvertPar("plateforme.roles.gerer")));

    private final PlateformeVhpEnMemoire plateforme = new PlateformeVhpEnMemoire();

    private PublierLeManifesteVhp publier(String version) {
        return new PublierLeManifesteVhp(new ComposerLeManifesteVhp("SAD", new ComposerLeManifesteVhp.Declarations(
                MODULES, CatalogueDesPermissions.depuis(MODULES).composables(), ECRANS,
                () -> new VersionDeLApplication(version, Optional.empty(), Optional.empty()))), plateforme);
    }

    @Test
    @DisplayName("le manifeste publié décrit les modules facultatifs, les permissions et les écrans d'administration")
    void manifestePublie() {
        PublierLeManifesteVhp.Bilan bilan = publier("0.1.0-SNAPSHOT").executer();

        ManifesteVhp manifeste = plateforme.manifeste().orElseThrow();
        assertThat(bilan.manifeste()).isSameAs(manifeste);
        assertThat(bilan.resultat()).isEqualTo(PublicationDuManifesteVhp.Resultat.ENREGISTRE);
        assertThat(manifeste.identite()).isEqualTo(new ManifesteVhp.Identite("SAD", "module.sad.nom", "0.1.0"));
        assertThat(manifeste.fonctionnalites()).containsExactly(
                new FonctionnaliteVhp("SAD.DOSSIER_SANTE", "module.dossier-sante.libelle", false, false),
                new FonctionnaliteVhp("SAD.DOSSIER_SANTE.MESSAGERIE_USAGER",
                        "fonctionnalite.dossier-sante.messagerieUsager.libelle", false, true));
        assertThat(manifeste.permissions()).containsExactly("sad.dossier-sante-plans-modeles.configurer",
                "sad.dossier-sante-plans.lire", "sad.module.acceder", "sad.plateforme-roles.gerer");
        assertThat(manifeste.sections()).containsExactly(
                new SectionVhp("administration-roles", "sad.section.administration-roles", "/administration/roles",
                        "sad.plateforme-roles.gerer", Optional.empty()),
                new SectionVhp("plans", "sad.section.plans", "/plans", "sad.dossier-sante-plans-modeles.configurer",
                        Optional.of("SAD.DOSSIER_SANTE")));
    }

    @Test
    @DisplayName("la version publiée est celle de la construction, sans son qualificatif")
    void version() {
        assertThat(publier("1.4.2+build.7").executer().manifeste().identite().version()).isEqualTo("1.4.2");
    }

    @Test
    @DisplayName("une panne remonte à l'appelant, qui décide de reprendre")
    void panne() {
        plateforme.enPanne(true);

        assertThatThrownBy(() -> publier("0.1.0").executer()).isInstanceOf(PublicationVhpImpossible.class);
    }
}
