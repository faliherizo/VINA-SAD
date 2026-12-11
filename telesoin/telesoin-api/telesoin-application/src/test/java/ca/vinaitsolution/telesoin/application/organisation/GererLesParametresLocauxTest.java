package ca.vinaitsolution.telesoin.application.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.organisation.Localisation;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.organisation.ValeurResolue;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 1.3 du Devis (ADR-0024) — l'administration fixe un paramètre pour un territoire ou une
 * unité; la lecture dit ce qui vaut en chaque lieu, et d'où cela vient; rien ne franchit
 * l'établissement.
 */
@DisplayName("Paramètres par territoire et par unité : administration (critère 1.3)")
class GererLesParametresLocauxTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T17:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate AUJOURDHUI = LocalDate.of(2027, 1, 15);
    private static final String CIBLE = "chargeDeCasCibleParIntervenant";
    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("usager", "1", Set.of(), Set.of("usager"), true)
                    .avecParametres(ChampDeConfiguration.entier(CIBLE, 0, 500, 0),
                            ChampDeConfiguration.entier("autre", 0, 9, 1))
                    .localisables(CIBLE),
            DescripteurDeModule.declarer("rapports", "1", Set.of(), Set.of("rapport"), false)
                    .avecParametres(ChampDeConfiguration.entier("seuil", 0, 9, 1)).localisables("seuil"),
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true)
                    .avecParametres(ChampDeConfiguration.entier("journal", 1, 9, 7))));

    private DepotsEnMemoire.Organisation organisation;
    private ParametresDEssai etablissement;
    private ParametresDesLieux lieux;
    private GererLesParametresLocaux gerer;

    @BeforeEach
    void preparer() {
        organisation = new DepotsEnMemoire.Organisation();
        etablissement = new ParametresDEssai();
        DepotModulesDuTenant aucun = new DepotModulesDuTenant() {
            @Override
            public ModulesDuTenant de(IdentifiantEtablissement vise) {
                return ModulesDuTenant.aucun(vise);
            }

            @Override
            public void enregistrer(ModulesDuTenant modules) {
                throw new UnsupportedOperationException();
            }
        };
        SocleOrganisationnelEnMemoire.Surcharges surcharges = new SocleOrganisationnelEnMemoire.Surcharges();
        lieux = new ParametresDesLieux(new ParametresDEtablissement(CATALOGUE, etablissement, HORLOGE), CATALOGUE,
                surcharges);
        gerer = new GererLesParametresLocaux(lieux, surcharges, organisation,
                new GardeDesModules(CATALOGUE, aucun, vise -> HORLOGE));
        organisation.enregistrerTerritoire(new Territoire("BAIE-DES-CHALEURS", ICI, "La Baie-des-Chaleurs"));
        organisation.enregistrerTerritoire(new Territoire("ROCHER-PERCE", ICI, "Le Rocher-Percé"));
        organisation.enregistrerTerritoire(new Territoire("HAUTE-GASPESIE", ICI, "La Haute-Gaspésie").desactive());
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "BAIE-DES-CHALEURS", "Unité 1", null));
        organisation.enregistrerPointDeService(new PointDeService("UNITE-2", ICI, "BAIE-DES-CHALEURS", "Unité 2", null)
                .desactive());
    }

    private static ContexteAutorisation administration(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin", etablissement, Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    }

    private GererLesParametresLocaux.VueSurcharge surcharger(String niveau, String code, String valeur, LocalDate du) {
        return gerer.surcharger(administration(ICI), "usager", CIBLE,
                new GererLesParametresLocaux.CommandeSurcharge(niveau, code, valeur, du));
    }

    @Test
    @DisplayName("unité > territoire > établissement > défaut : chaque lieu dit sa valeur et sa provenance")
    void resolution() {
        etablissement.avec(ICI, "usager", CIBLE, "40");
        surcharger("TERRITOIRE", "baie-des-chaleurs", "30", null);
        surcharger("UNITE", "UNITE-1", "22", null);

        GererLesParametresLocaux.VueModuleLocal module = gerer.lister(administration(ICI)).getFirst();

        assertThat(module.module()).isEqualTo("usager");
        assertThat(module.champs()).extracting(champ -> champ.cle()).containsExactly(CIBLE);
        assertThat(module.etablissement()).containsExactly(new ValeurResolue(CIBLE, "40", "ETABLISSEMENT", ""));
        assertThat(module.territoires()).extracting(GererLesParametresLocaux.VueLieu::code)
                .containsExactlyInAnyOrder("BAIE-DES-CHALEURS", "ROCHER-PERCE", "HAUTE-GASPESIE");
        GererLesParametresLocaux.VueLieu baie = module.territoires().stream()
                .filter(lieu -> lieu.code().equals("BAIE-DES-CHALEURS")).findFirst().orElseThrow();
        assertThat(baie.valeurs()).containsExactly(new ValeurResolue(CIBLE, "30", "TERRITOIRE", "BAIE-DES-CHALEURS"));
        assertThat(baie.historique()).singleElement().satisfies(surcharge -> {
            assertThat(surcharge.valeur()).isEqualTo("30");
            assertThat(surcharge.effectifDu()).isEqualTo(AUJOURDHUI);
            assertThat(surcharge.auteur()).isEqualTo("admin");
        });
        assertThat(baie.unites()).extracting(lieu -> lieu.valeurs().getFirst().valeur()).containsExactly("22", "30");
        assertThat(lieux.enVigueur(ICI, "usager", Localisation.deLUnite(
                new PointDeService("UNITE-1", ICI, "BAIE-DES-CHALEURS", "Unité 1", null))).entier(CIBLE)).isEqualTo(22);
    }

    @Test
    @DisplayName("chaque paramètre est nommé par son libellé; un paramètre sans libellé garde sa clé (US-613)")
    void libelles() {
        assertThat(gerer.lister(administration(ICI)).getFirst().champs().getFirst().libelle()).isEqualTo(CIBLE);

        GererLesParametresLocaux nomme = gerer.nommePar(cle -> "parametre.chargeDeCasCibleParIntervenant.libelle"
                .equals(cle) ? java.util.Optional.of("Charge de cas visée") : java.util.Optional.empty());
        assertThat(nomme.lister(administration(ICI))).extracting(module -> module.champs().getFirst().libelle())
                .containsExactly("Charge de cas visée");
        assertThat(nomme.surcharger(administration(ICI), "usager", CIBLE,
                new GererLesParametresLocaux.CommandeSurcharge("UNITE", "UNITE-1", "12", null)).valeur())
                .as("le cas d'utilisation nommé administre comme l'autre").isEqualTo("12");
    }

    @Test
    @DisplayName("revenir à la valeur héritée s'inscrit à l'historique, sans valeur")
    void retourALHeritage() {
        surcharger("UNITE", "UNITE-1", "22", null);
        GererLesParametresLocaux.VueSurcharge retour = surcharger("UNITE", "UNITE-1", "", AUJOURDHUI.plusDays(1));

        assertThat(retour.valeur()).isNull();
        assertThat(lieux.charger(ICI, "usager").historique(
                ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge.unite("UNITE-1"))).hasSize(2);
    }

    @Test
    @DisplayName("un lieu inconnu, désactivé ou d'un autre établissement ne reçoit rien")
    void lieux() {
        assertThatThrownBy(() -> surcharger("TERRITOIRE", "HAUTE-GASPESIE", "10", null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivé");
        assertThatThrownBy(() -> surcharger("UNITE", "UNITE-2", "10", null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> surcharger("UNITE", "INCONNUE", "10", null)).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> surcharger("TERRITOIRE", "INCONNU", "10", null))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.surcharger(administration(VOISIN), "usager", CIBLE,
                new GererLesParametresLocaux.CommandeSurcharge("TERRITOIRE", "ROCHER-PERCE", "10", null)))
                .as("cloisonnement entre établissements").isInstanceOf(RessourceIntrouvable.class);
        assertThat(gerer.lister(administration(VOISIN)).getFirst().territoires()).isEmpty();
    }

    @Test
    @DisplayName("une surcharge d'un établissement ne vaut jamais dans un autre")
    void cloisonnement() {
        surcharger("TERRITOIRE", "ROCHER-PERCE", "25", null);

        assertThat(lieux.enVigueur(VOISIN, "usager", Localisation.duTerritoire("ROCHER-PERCE")).entier(CIBLE))
                .isZero();
        assertThat(lieux.enVigueur(ICI, "usager", Localisation.duTerritoire("ROCHER-PERCE")).entier(CIBLE))
                .isEqualTo(25);
    }

    @Test
    @DisplayName("refuse ce qui vaut pour tout l'établissement, un module inactif ou inconnu, et qui n'administre pas")
    void refus() {
        assertThatThrownBy(() -> gerer.surcharger(administration(ICI), "usager", "autre",
                new GererLesParametresLocaux.CommandeSurcharge("TERRITOIRE", "ROCHER-PERCE", "5", null)))
                .isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> gerer.surcharger(administration(ICI), "rapports", "seuil",
                new GererLesParametresLocaux.CommandeSurcharge("TERRITOIRE", "ROCHER-PERCE", "5", null)))
                .isInstanceOf(ModuleInactif.class);
        assertThatThrownBy(() -> lieux.charger(ICI, "inconnu")).isInstanceOf(RessourceIntrouvable.class);
        ContexteAutorisation pilote = new ContexteAutorisation("p", ICI, Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE));
        assertThatThrownBy(() -> gerer.lister(pilote)).isInstanceOf(AccesRefuse.class);
        assertThat(gerer.lister(administration(ICI))).extracting(GererLesParametresLocaux.VueModuleLocal::module)
                .as("un module inactif ne montre pas ses paramètres").containsExactly("usager");
        assertThat(lieux.modulesLocalisables()).extracting(module -> module.cle().valeur())
                .containsExactlyInAnyOrder("usager", "rapports");
    }
}
