package ca.vinaitsolution.telesoin.application.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critères 1.2 et 1.3 du Devis — la structure SAD s'administre sans développement : une unité se
 * qualifie (type, services), territoires et unités se désactivent sans se supprimer, et rien de neuf
 * ne se rattache à ce qui est désactivé.
 */
@DisplayName("Structure SAD administrée (critères 1.2, 1.3)")
class StructureSadApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();

    private DepotsEnMemoire.Organisation depot;
    private ReferentielsDEssai referentiels;
    private GererLOrganisation gerer;

    @BeforeEach
    void preparer() {
        depot = new DepotsEnMemoire.Organisation();
        referentiels = new ReferentielsDEssai();
        gerer = new GererLOrganisation(depot, referentiels.consultation());
        gerer.creerUnTerritoire(pilote(), new GererLOrganisation.CommandeTerritoire("BAIE-DES-CHALEURS",
                "La Baie-des-Chaleurs"));
        gerer.creerUnPointDeService(pilote(), new GererLOrganisation.CommandePointDeService("UNITE-1",
                "BAIE-DES-CHALEURS", "Unité 1", null));
    }

    private static ContexteAutorisation pilote() {
        return new ContexteAutorisation("pilote", ICI, Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private GererLOrganisation.CommandeModificationPointDeService description(UUID type, Set<UUID> services,
                                                                             boolean actif) {
        return new GererLOrganisation.CommandeModificationPointDeService("Unité 1 renommée", "1 rue", type, services,
                actif);
    }

    @Test
    @DisplayName("une unité se qualifie d'un type et de services, relus avec leurs libellés")
    void qualifier() {
        UUID clsc = valeur(ReferentielsDeLOrganisation.TYPE_D_UNITE, "CLSC");
        UUID soins = valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS");
        UUID aide = valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "AIDE_A_DOMICILE");

        gerer.modifierUnPointDeService(pilote(), "unite-1", description(clsc, Set.of(soins, aide), true));

        GererLOrganisation.VuePointDeService vue = gerer.pointsDeService(pilote(), null).getFirst();
        assertThat(vue.libelle()).isEqualTo("Unité 1 renommée");
        assertThat(vue.type().libelle()).isEqualTo("CLSC");
        assertThat(vue.services()).extracting(VueChoix::libelle).containsExactly("Aide à domicile", "Soins infirmiers");
        assertThat(vue.actif()).isTrue();
    }

    @Test
    @DisplayName("une unité sans type ni service le reste : rien n'est inventé")
    void sansQualification() {
        gerer.modifierUnPointDeService(pilote(), "UNITE-1", description(null, null, true));

        GererLOrganisation.VuePointDeService vue = gerer.pointsDeService(pilote(), "BAIE-DES-CHALEURS").getFirst();
        assertThat(vue.type()).isNull();
        assertThat(vue.services()).isEmpty();
    }

    @Test
    @DisplayName("une valeur désactivée ne se choisit plus, mais celle déjà retenue reste lisible et gardée")
    void valeursDesactivees() {
        UUID clsc = valeur(ReferentielsDeLOrganisation.TYPE_D_UNITE, "CLSC");
        UUID soins = valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS");
        UUID aide = valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "AIDE_A_DOMICILE");
        gerer.modifierUnPointDeService(pilote(), "UNITE-1", description(clsc, Set.of(soins), true));
        referentiels.desactiver(ICI, ReferentielsDeLOrganisation.TYPE_D_UNITE, clsc);
        referentiels.desactiver(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, soins);
        referentiels.desactiver(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, aide);

        gerer.modifierUnPointDeService(pilote(), "UNITE-1", description(clsc, Set.of(soins), true));
        GererLOrganisation.VuePointDeService vue = gerer.pointsDeService(pilote(), null).getFirst();
        assertThat(vue.type().active()).isFalse();
        assertThat(vue.services()).singleElement().extracting(VueChoix::active).isEqualTo(false);
        assertThatThrownBy(() -> gerer.modifierUnPointDeService(pilote(), "UNITE-1",
                description(clsc, Set.of(soins, aide), true))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("désactivée");
        UUID port = valeur(ReferentielsDeLOrganisation.TYPE_D_UNITE, "PORT_D_ATTACHE");
        referentiels.desactiver(ICI, ReferentielsDeLOrganisation.TYPE_D_UNITE, port);
        assertThatThrownBy(() -> gerer.modifierUnPointDeService(pilote(), "UNITE-1",
                description(port, Set.of(soins), true))).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("territoire et unité se désactivent sans disparaître, puis se réactivent")
    void desactiver() {
        gerer.modifierUnTerritoire(pilote(), "baie-des-chaleurs",
                new GererLOrganisation.CommandeModificationTerritoire("RLS de La Baie-des-Chaleurs", false));
        gerer.modifierUnPointDeService(pilote(), "UNITE-1", description(null, Set.of(), false));

        assertThat(gerer.territoires(pilote())).singleElement().satisfies(territoire -> {
            assertThat(territoire.actif()).isFalse();
            assertThat(territoire.libelle()).isEqualTo("RLS de La Baie-des-Chaleurs");
            assertThat(territoire.pointsDeService()).isEqualTo(1);
        });
        assertThat(gerer.pointsDeService(pilote(), null)).singleElement()
                .extracting(GererLOrganisation.VuePointDeService::actif).isEqualTo(false);

        gerer.modifierUnTerritoire(pilote(), "BAIE-DES-CHALEURS",
                new GererLOrganisation.CommandeModificationTerritoire("La Baie-des-Chaleurs", true));
        assertThat(gerer.territoires(pilote()).getFirst().actif()).isTrue();
    }

    @Test
    @DisplayName("rien de neuf ne se rattache à un territoire ou une unité désactivés")
    void rienDeNeuf() {
        gerer.modifierUnPointDeService(pilote(), "UNITE-1", description(null, Set.of(), false));
        assertThatThrownBy(() -> gerer.constituerUneEquipe(pilote(),
                new GererLOrganisation.CommandeEquipe("UNITE-1", "Équipe", Set.of("inf.a"))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");

        gerer.modifierUnTerritoire(pilote(), "BAIE-DES-CHALEURS",
                new GererLOrganisation.CommandeModificationTerritoire("La Baie-des-Chaleurs", false));
        assertThatThrownBy(() -> gerer.creerUnPointDeService(pilote(), new GererLOrganisation.CommandePointDeService(
                "UNITE-2", "BAIE-DES-CHALEURS", "Unité 2", null)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivé");
    }

    @Test
    @DisplayName("modifier exige la gestion de l'organisation, et un lieu de l'établissement")
    void droitsEtCloisonnement() {
        ContexteAutorisation intervenant = new ContexteAutorisation("inf", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
        ContexteAutorisation voisin = new ContexteAutorisation("pilote", IdentifiantEtablissement.abitibiTemiscamingue(),
                Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE));
        GererLOrganisation.CommandeModificationTerritoire commande =
                new GererLOrganisation.CommandeModificationTerritoire("X", true);

        assertThatThrownBy(() -> gerer.modifierUnTerritoire(intervenant, "BAIE-DES-CHALEURS", commande))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.modifierUnPointDeService(intervenant, "UNITE-1",
                description(null, Set.of(), true))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.modifierUnTerritoire(voisin, "BAIE-DES-CHALEURS", commande))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.modifierUnPointDeService(voisin, "UNITE-1",
                description(null, Set.of(), true))).isInstanceOf(RessourceIntrouvable.class);
    }
}
