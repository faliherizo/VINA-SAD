package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critères 1.3, 5.10 et 12.1 du Devis — l'usager se rattache à son territoire et à ses programmes, et
 * la charge des territoires lit, unité par unité, la cible qui y vaut (premier paramètre lu par lieu).
 */
@DisplayName("Rattachement des usagers et charge des territoires (critères 1.3, 5.10)")
class RattachementsEtChargeTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T17:00:00Z"), ZoneOffset.UTC);
    private static final String CIBLE = ConsulterLaChargeDesTerritoires.CHARGE_CIBLE;
    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("usager", "1", Set.of(), Set.of("usager"), true)
                    .avecParametres(ChampDeConfiguration.entier(CIBLE, 0, 500, 0)).localisables(CIBLE)));

    private DepotsEnMemoire.Usagers usagers;
    private DepotsEnMemoire.Organisation organisation;
    private SocleOrganisationnelEnMemoire.Rattachements rattachements;
    private SocleOrganisationnelEnMemoire.Ports ports;
    private SocleOrganisationnelEnMemoire.Surcharges surcharges;
    private ParametresDEssai parametres;
    private ReferentielsDEssai referentiels;
    private RattacherLesUsagers rattacher;
    private ConsulterLaChargeDesTerritoires charge;

    @BeforeEach
    void preparer() {
        usagers = new DepotsEnMemoire.Usagers();
        organisation = new DepotsEnMemoire.Organisation();
        rattachements = new SocleOrganisationnelEnMemoire.Rattachements();
        ports = new SocleOrganisationnelEnMemoire.Ports();
        surcharges = new SocleOrganisationnelEnMemoire.Surcharges();
        parametres = new ParametresDEssai();
        referentiels = new ReferentielsDEssai();
        rattacher = new RattacherLesUsagers(usagers, rattachements, organisation, referentiels.consultation());
        charge = new ConsulterLaChargeDesTerritoires(organisation, ports, rattachements,
                new ParametresDesLieux(new ParametresDEtablissement(CATALOGUE, parametres, HORLOGE), CATALOGUE,
                        surcharges), referentiels.consultation());
        organisation.enregistrerTerritoire(new Territoire("BAIE-DES-CHALEURS", ICI, "La Baie-des-Chaleurs"));
        organisation.enregistrerTerritoire(new Territoire("ROCHER-PERCE", ICI, "Le Rocher-Percé"));
        organisation.enregistrerTerritoire(new Territoire("HAUTE-GASPESIE", ICI, "La Haute-Gaspésie").desactive());
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "BAIE-DES-CHALEURS", "Unité 1", null));
        organisation.enregistrerPointDeService(new PointDeService("UNITE-2", ICI, "BAIE-DES-CHALEURS", "Unité 2", null));
        organisation.enregistrerPointDeService(new PointDeService("UNITE-3", ICI, "ROCHER-PERCE", "Unité 3", null));
    }

    private static ContexteAutorisation en(IdentifiantEtablissement etablissement, Role role) {
        return new ContexteAutorisation("pilote", etablissement, Set.of(), EnumSet.of(role));
    }

    private IdentifiantUsager inscrire(IdentifiantEtablissement ou, String nam, String nom) {
        Usager usager = Usager.inscrire(ou, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, "Prénom",
                LocalDate.of(1940, 1, 1), null, null), SourceUsager.SAISIE_MANUELLE, HORLOGE.instant(), "essai");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    /* Un NAM valide par rang : le chiffre de contrôle se cherche plutôt que de se recopier. */
    private static String nam(int rang) {
        String debut = "GAGP4001%02d1".formatted(rang + 1);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private UUID programme(String code) {
        return referentiels.valeur(ICI, ReferentielsDeLOrganisation.PROGRAMME, code);
    }

    private void rattacher(IdentifiantUsager usager, String territoire, UUID... programmes) {
        rattacher.rattacher(en(ICI, Role.ROLE_TS_PILOTAGE), usager,
                new RattacherLesUsagers.CommandeRattachement(territoire, Set.of(programmes)));
    }

    @Nested
    @DisplayName("Rattacher un usager")
    class Rattacher {

        @Test
        @DisplayName("territoire et programmes se fixent et se relisent; l'usager non rattaché paraît sans rien")
        void fixerEtRelire() {
            IdentifiantUsager lucie = inscrire(ICI, "TREL48531216", "Tremblay");
            IdentifiantUsager paul = inscrire(ICI, nam(9), "Gagnon");
            rattacher(lucie, "baie-des-chaleurs", programme("SAPA"), programme("SANTE_PHYSIQUE"));

            List<RattacherLesUsagers.VueRattachement> page = rattacher.rechercher(en(ICI, Role.ROLE_TS_ADMINISTRATION),
                    null, new Pagination(0, 25)).elements();
            assertThat(page).satisfiesExactly(
                    vue -> {
                        assertThat(vue.usager()).isEqualTo(lucie.toString());
                        assertThat(vue.territoire()).isEqualTo(new RattacherLesUsagers.VueTerritoire(
                                "BAIE-DES-CHALEURS", "La Baie-des-Chaleurs", true));
                        assertThat(vue.programmes()).extracting(VueChoix::code).containsExactly("SANTE_PHYSIQUE", "SAPA");
                    },
                    vue -> {
                        assertThat(vue.usager()).isEqualTo(paul.toString());
                        assertThat(vue.territoire()).isNull();
                        assertThat(vue.programmes()).isEmpty();
                    });
        }

        @Test
        @DisplayName("un territoire ou un programme choisi de neuf doit être actif; ce qui est gardé le reste")
        void choixNouveauxActifs() {
            IdentifiantUsager lucie = inscrire(ICI, "TREL48531216", "Tremblay");
            organisation.enregistrerTerritoire(new Territoire("HAUTE-GASPESIE", ICI, "La Haute-Gaspésie"));
            rattacher(lucie, "HAUTE-GASPESIE", programme("SAPA"));
            organisation.enregistrerTerritoire(new Territoire("HAUTE-GASPESIE", ICI, "La Haute-Gaspésie").desactive());
            referentiels.desactiver(ICI, ReferentielsDeLOrganisation.PROGRAMME, programme("SAPA"));

            rattacher(lucie, "HAUTE-GASPESIE", programme("SAPA"), programme("DP_DI_TSA"));
            IdentifiantUsager paul = inscrire(ICI, nam(9), "Gagnon");
            assertThatThrownBy(() -> rattacher(paul, "HAUTE-GASPESIE")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("désactivé");
            assertThatThrownBy(() -> rattacher(paul, null, programme("SAPA"))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> rattacher(paul, "INCONNU")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'existe pas");
            rattacher.rattacher(en(ICI, Role.ROLE_TS_PILOTAGE), paul,
                    new RattacherLesUsagers.CommandeRattachement(null, null));
            assertThat(rattachements.deCes(en(ICI, Role.ROLE_TS_PILOTAGE), List.of(paul))).singleElement()
                    .satisfies(rattachement -> assertThat(rattachement.territoire()).isEmpty());
        }

        @Test
        @DisplayName("un usager d'un autre établissement est introuvable; la gestion est réservée")
        void cloisonnementEtDroits() {
            IdentifiantUsager ailleurs = inscrire(VOISIN, "TREL48531216", "Tremblay");

            assertThatThrownBy(() -> rattacher(ailleurs, "BAIE-DES-CHALEURS")).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> rattacher.rechercher(en(ICI, Role.ROLE_TS_INTERVENANT), null,
                    new Pagination(0, 25))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rattacher.rattacher(en(ICI, Role.ROLE_TS_INSCRIPTION), ailleurs,
                    new RattacherLesUsagers.CommandeRattachement(null, Set.of()))).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Charge des territoires")
    class Charge {

        @Test
        @DisplayName("la cible se résout unité par unité : unité, territoire, établissement, défaut")
        void cibleParUnite() {
            parametres.avec(ICI, "usager", CIBLE, "40");
            surcharges.ajouter(ICI, new SurchargeDeParametre(CibleDeSurcharge.territoire("BAIE-DES-CHALEURS"),
                    new CleDeModule("usager"), CIBLE, Optional.of("30"), LocalDate.EPOCH, "admin", Instant.EPOCH));
            surcharges.ajouter(ICI, new SurchargeDeParametre(CibleDeSurcharge.unite("UNITE-1"),
                    new CleDeModule("usager"), CIBLE, Optional.of("2"), LocalDate.EPOCH, "admin", Instant.EPOCH));
            ports.enregistrer(new PortDAttache(ICI, "inf.a", "UNITE-1"));
            ports.enregistrer(new PortDAttache(ICI, "inf.b", "UNITE-1"));
            ports.enregistrer(new PortDAttache(ICI, "inf.c", "UNITE-2"));
            IdentifiantUsager lucie = inscrire(ICI, "TREL48531216", "Tremblay");
            rattacher(lucie, "BAIE-DES-CHALEURS", programme("SAPA"));
            for (int i = 0; i < 4; i++) {
                rattacher(inscrire(ICI, nam(i), "Gagnon"), "BAIE-DES-CHALEURS");
            }

            ConsulterLaChargeDesTerritoires.VueCharge vue = charge.consulter(en(ICI, Role.ROLE_TS_ADMINISTRATION));

            assertThat(vue.le()).isEqualTo(LocalDate.of(2027, 1, 15));
            ConsulterLaChargeDesTerritoires.VueTerritoire baie = vue.territoires().getFirst();
            assertThat(baie.unites()).satisfiesExactly(
                    unite -> assertThat(unite).isEqualTo(new ConsulterLaChargeDesTerritoires.VueUnite("UNITE-1",
                            "Unité 1", true, 2, 2, "UNITE", "UNITE-1")),
                    unite -> assertThat(unite).isEqualTo(new ConsulterLaChargeDesTerritoires.VueUnite("UNITE-2",
                            "Unité 2", true, 1, 30, "TERRITOIRE", "BAIE-DES-CHALEURS")));
            assertThat(baie.usagers()).isEqualTo(5);
            assertThat(baie.intervenants()).isEqualTo(3);
            assertThat(baie.capacite()).isEqualTo(34);
            assertThat(baie.depassement()).isZero();
            assertThat(baie.programmes()).singleElement().satisfies(programme -> {
                assertThat(programme.programme().code()).isEqualTo("SAPA");
                assertThat(programme.usagers()).isEqualTo(1);
            });
            ConsulterLaChargeDesTerritoires.VueTerritoire rocher = vue.territoires().get(1);
            assertThat(rocher.unites()).singleElement().satisfies(unite -> {
                assertThat(unite.cible()).isEqualTo(40);
                assertThat(unite.provenance()).isEqualTo("ETABLISSEMENT");
            });
            assertThat(rocher.usagers()).isZero();
            assertThat(vue.territoires().get(2).actif()).as("un territoire désactivé reste lu").isFalse();
        }

        @Test
        @DisplayName("sans cible fixée, la capacité est nulle et le défaut le dit; rien d'un autre établissement")
        void sansCible() {
            ports.enregistrer(new PortDAttache(ICI, "inf.a", "UNITE-3"));

            ConsulterLaChargeDesTerritoires.VueTerritoire rocher = charge.consulter(en(ICI, Role.ROLE_TS_PILOTAGE))
                    .territoires().get(1);
            assertThat(rocher.capacite()).isZero();
            assertThat(rocher.capacitePartielle()).isTrue();
            assertThat(rocher.unites().getFirst().provenance()).isEqualTo("DEFAUT");
            assertThat(charge.consulter(en(VOISIN, Role.ROLE_TS_PILOTAGE)).territoires()).isEmpty();
            assertThatThrownBy(() -> charge.consulter(en(ICI, Role.ROLE_TS_INTERVENANT)))
                    .isInstanceOf(AccesRefuse.class);
        }
    }
}
