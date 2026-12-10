package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesModulesDuTenant.VueModuleDuTenant;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DependanceInactive;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleSocle;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Modules des établissements : gestion et garde (US-104)")
class ModulesDuTenantApplicationTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    /** 23 h 30 à Québec le 16 : déjà le 17 en UTC. La garde raisonne en date locale. */
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-03-17T03:30:00Z"), QUEBEC);
    private static final LocalDate AUJOURDHUI = LocalDate.parse("2027-03-16");
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement BSL = new IdentifiantEtablissement("SQ-BSL");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme", "tenant"), true),
            DescripteurDeModule.declarer("organisation", "1", Set.of("plateforme"), Set.of("organisation"), false),
            DescripteurDeModule.declarer("education", "1", Set.of("organisation"), Set.of("education"), false)));

    /** Double fidèle au port : un tenant inconnu rend un état vide. */
    private static final class ModulesEnMemoire implements DepotModulesDuTenant {
        final Map<IdentifiantEtablissement, ModulesDuTenant> etats = new HashMap<>();

        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return etats.getOrDefault(etablissement, ModulesDuTenant.aucun(etablissement));
        }

        @Override
        public void enregistrer(ModulesDuTenant modules) {
            etats.put(modules.etablissement(), modules);
        }
    }

    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final ModulesEnMemoire depot = new ModulesEnMemoire();
    private final GererLesModulesDuTenant gerer =
            new GererLesModulesDuTenant(etablissements, depot, CATALOGUE, vise -> HORLOGE);
    private final GardeDesModules garde = new GardeDesModules(CATALOGUE, depot, vise -> HORLOGE);

    {
        etablissements.enregistrer(Etablissement.inscrire(GIM, "Gaspésie", "exploitation", Instant.EPOCH));
        etablissements.enregistrer(Etablissement.inscrire(BSL, "Bas-Saint-Laurent", "exploitation", Instant.EPOCH));
    }

    private static ContexteAutorisation exploitant() {
        return new ContexteAutorisation("exploitation", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    }

    private static ContexteAutorisation intervenante(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("inf", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    @Nested
    @DisplayName("Gestion par l'exploitant")
    class Gestion {

        @Test
        @DisplayName("active aujourd'hui par défaut, liste l'état de chaque module, désactive")
        void cycle() {
            gerer.activer(exploitant(), "SQ-GIM", "organisation", null);
            gerer.activer(exploitant(), "SQ-GIM", "education", AUJOURDHUI.plusDays(10));

            assertThat(gerer.lister(exploitant(), "SQ-GIM")).containsExactly(
                    new VueModuleDuTenant("education", false, false, AUJOURDHUI.plusDays(10), null,
                            List.of("organisation")),
                    new VueModuleDuTenant("organisation", false, true, AUJOURDHUI, null,
                            List.of("plateforme")),
                    new VueModuleDuTenant("plateforme", true, true, null, null, List.of()));

            gerer.desactiver(exploitant(), "SQ-GIM", "education", null);
            assertThat(depot.de(GIM).activationDe(new CleDeModule("education")))
                    .as("désactivée avant sa date d'effet, l'activation est annulée").isEmpty();
            gerer.desactiver(exploitant(), "SQ-GIM", "organisation", AUJOURDHUI.plusDays(1));
            assertThat(depot.de(GIM).activationDe(new CleDeModule("organisation")).orElseThrow().fin())
                    .contains(AUJOURDHUI.plusDays(1));
        }

        @Test
        @DisplayName("réservée à l'exploitant; refuse un établissement inconnu; applique les règles du domaine")
        void refus() {
            ContexteAutorisation exploitant = exploitant();
            ContexteAutorisation intervenante = intervenante(GIM);

            assertThatThrownBy(() -> gerer.activer(intervenante, "SQ-GIM", "organisation", null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.desactiver(intervenante, "SQ-GIM", "organisation", null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.lister(intervenante, "SQ-GIM"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.lister(exploitant, "SQ-INCONNU"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.activer(exploitant, "SQ-GIM", "education", null))
                    .isInstanceOf(DependanceInactive.class);
        }
    }

    private static ContexteAutorisation superAdministration(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    }

    @Nested
    @DisplayName("ADR-0204 — l'établissement règle ses propres modules")
    class ParLEtablissement {

        @Test
        @DisplayName("active et désactive les siens, sans toucher l'établissement voisin")
        void lesSiensSeulement() {
            ContexteAutorisation gaspesie = superAdministration(GIM);

            activerOrganisation(gaspesie);
            assertThat(gerer.listerLesMiens(gaspesie))
                    .filteredOn(VueModuleDuTenant::actif).extracting(VueModuleDuTenant::cle)
                    .containsExactly("organisation", "plateforme");
            assertThat(depot.de(BSL).activationDe(new CleDeModule("organisation")))
                    .as("le voisin n'est pas touché").isEmpty();

            gerer.desactiverLeMien(gaspesie, "organisation", null);
            assertThat(gerer.listerLesMiens(gaspesie))
                    .filteredOn(VueModuleDuTenant::actif).extracting(VueModuleDuTenant::cle)
                    .containsExactly("plateforme");
        }

        private void activerOrganisation(ContexteAutorisation gaspesie) {
            gerer.activerLeMien(gaspesie, "organisation", null);
            assertThat(depot.de(GIM).activationDe(new CleDeModule("organisation")).orElseThrow().du())
                    .as("aujourd'hui par défaut").isEqualTo(AUJOURDHUI);
        }

        @Test
        @DisplayName("date d'effet choisie")
        void dateDEffet() {
            gerer.activerLeMien(superAdministration(GIM), "organisation", AUJOURDHUI.plusDays(3));
            gerer.desactiverLeMien(superAdministration(GIM), "organisation", AUJOURDHUI.plusDays(5));

            assertThat(depot.de(GIM).activationDe(new CleDeModule("organisation")).orElseThrow().fin())
                    .contains(AUJOURDHUI.plusDays(5));
        }

        @Test
        @DisplayName("refusé à qui n'a pas la permission; le socle et les dépendances restent gardés")
        void refus() {
            ContexteAutorisation intervenante = intervenante(GIM);
            ContexteAutorisation gaspesie = superAdministration(GIM);

            assertThatThrownBy(() -> gerer.listerLesMiens(intervenante)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.activerLeMien(intervenante, "organisation", null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.desactiverLeMien(intervenante, "organisation", null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.listerLesMiens(exploitant()))
                    .as("l'exploitant passe par son propre écran").isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.desactiverLeMien(gaspesie, "plateforme", null))
                    .isInstanceOf(ModuleSocle.class);
            assertThatThrownBy(() -> gerer.activerLeMien(gaspesie, "education", null))
                    .isInstanceOf(DependanceInactive.class);
        }

        @Test
        @DisplayName("une permission résolue l'accorde à un rôle personnalisé, et son absence la retire")
        void parPermission() {
            ContexteAutorisation avec = intervenante(GIM).avecPermissions(Set.of("plateforme.modules.activer"));
            ContexteAutorisation sans = superAdministration(GIM).avecPermissions(Set.of());

            assertThatCode(() -> gerer.listerLesMiens(avec)).doesNotThrowAnyException();
            assertThatThrownBy(() -> gerer.listerLesMiens(sans)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("DYN-05 — au calendrier de chaque établissement")
    class CalendrierDeLEtablissement {

        /** Le Bas-Saint-Laurent de l'essai est à l'heure de Kiritimati (UTC+14) : déjà le 17 à 17 h 30. */
        private final CalendrierDesEtablissements calendrier =
                vise -> vise.equals(BSL) ? HORLOGE.withZone(ZoneId.of("Pacific/Kiritimati")) : HORLOGE;
        private final GererLesModulesDuTenant gererAuCalendrier =
                new GererLesModulesDuTenant(etablissements, depot, CATALOGUE, calendrier);
        private final GardeDesModules gardeAuCalendrier = new GardeDesModules(CATALOGUE, depot, calendrier);

        @Test
        @DisplayName("une activation datée prend effet au jour civil de l'établissement, non à celui de la plateforme")
        void activationAuJourDeLEtablissement() {
            LocalDate le17 = AUJOURDHUI.plusDays(1);
            gererAuCalendrier.activer(exploitant(), "SQ-BSL", "organisation", le17);
            gererAuCalendrier.activer(exploitant(), "SQ-GIM", "organisation", le17);
            CleDeModule organisation = new CleDeModule("organisation");

            assertThat(gardeAuCalendrier.estActif(intervenante(BSL), organisation)).as("le 17 à Kiritimati").isTrue();
            assertThat(gardeAuCalendrier.estActif(intervenante(GIM), organisation)).as("encore le 16 à Toronto").isFalse();
            assertThat(gardeAuCalendrier.modulesOfferts(intervenante(BSL)).test(organisation)).isTrue();
            assertThat(gererAuCalendrier.lister(exploitant(), "SQ-BSL"))
                    .filteredOn(vue -> vue.cle().equals("organisation")).singleElement()
                    .extracting(VueModuleDuTenant::actif).isEqualTo(true);
        }

        @Test
        @DisplayName("« aujourd'hui » par défaut est l'aujourd'hui de l'établissement visé, pour activer comme pour désactiver")
        void aujourdhuiParDefaut() {
            gererAuCalendrier.activer(exploitant(), "SQ-BSL", "organisation", null);
            gererAuCalendrier.activer(exploitant(), "SQ-GIM", "organisation", null);

            assertThat(depot.de(BSL).activationDe(new CleDeModule("organisation")).orElseThrow().du())
                    .isEqualTo(AUJOURDHUI.plusDays(1));
            assertThat(depot.de(GIM).activationDe(new CleDeModule("organisation")).orElseThrow().du())
                    .isEqualTo(AUJOURDHUI);

            gererAuCalendrier.desactiver(exploitant(), "SQ-BSL", "organisation", null);
            assertThat(depot.de(BSL).activationDe(new CleDeModule("organisation")))
                    .as("désactivée le jour même de son effet à Kiritimati : l'activation est annulée").isEmpty();
        }
    }

    @Nested
    @DisplayName("Garde")
    class Garde {

        /** Cas d'utilisation fictifs, rangés dans les paquets dont ils prendraient le module. */
        @Test
        @DisplayName("refuse un cas d'utilisation d'un module inactif pour cet établissement seulement")
        void refuseModuleInactif() {
            gerer.activer(exploitant(), "SQ-BSL", "organisation", null);
            gerer.activer(exploitant(), "SQ-BSL", "education", null);
            gerer.activer(exploitant(), "SQ-GIM", "organisation", null);
            ContexteAutorisation gaspesie = intervenante(GIM);

            assertThatThrownBy(() -> garde.exigerActif(gaspesie,
                    ca.vinaitsolution.telesoin.application.education.GererLeContenuEducatif.class))
                    .isInstanceOf(ModuleInactif.class)
                    .satisfies(erreur -> assertThat(((ModuleInactif) erreur).module())
                            .isEqualTo(new CleDeModule("education")));
            assertThatCode(() -> garde.exigerActif(intervenante(BSL),
                    ca.vinaitsolution.telesoin.application.education.GererLeContenuEducatif.class))
                    .as("l'autre établissement n'est pas touché").doesNotThrowAnyException();
            assertThatCode(() -> garde.exigerActif(gaspesie,
                    ca.vinaitsolution.telesoin.application.organisation.GererLOrganisation.class))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("laisse passer le socle, et ce qui n'est pas un cas d'utilisation")
        void laissePasser() {
            ContexteAutorisation gaspesie = intervenante(GIM);

            assertThatCode(() -> garde.exigerActif(gaspesie, GererLesModulesDuTenant.class))
                    .as("plateforme est un socle").doesNotThrowAnyException();
            assertThatCode(() -> garde.exigerActif(gaspesie, String.class))
                    .as("hors de la couche application").doesNotThrowAnyException();
            assertThat(garde.moduleDe(
                    ca.vinaitsolution.telesoin.application.usager.GererLesUsagers.class))
                    .as("contexte non déclaré dans ce catalogue d'essai").isEmpty();
        }

        @Test
        @DisplayName("raisonne en date locale de l'établissement, non en UTC")
        void dateLocale() {
            gerer.activer(exploitant(), "SQ-GIM", "organisation", AUJOURDHUI.plusDays(1));
            ContexteAutorisation gaspesie = intervenante(GIM);

            assertThatThrownBy(() -> garde.exigerActif(gaspesie,
                    ca.vinaitsolution.telesoin.application.organisation.GererLOrganisation.class))
                    .as("le 17 en UTC, mais encore le 16 à Québec")
                    .isInstanceOf(ModuleInactif.class);
        }
    }
}
