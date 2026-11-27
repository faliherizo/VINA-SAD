package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.ConsulterLaPreparation.VuePoint;
import ca.vinaitsolution.telesoin.application.identite.ConsulterLaPreparation.VuePreparation;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ActivationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.ContactDEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-550 (DYN-SA-01 à DYN-SA-05, ADR-0148) — la liste de préparation d'un établissement, lue par l'exploitation. */
@DisplayName("Préparation d'un établissement avant sa mise en service (US-550)")
class ConsulterLaPreparationTest {

    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final Instant MAINTENANT = Instant.parse("2026-11-27T15:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 11, 27);
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitant",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
            DescripteurDeModule.declarer("telesuivi", "1", Set.of(), Set.of("mesure"), false)));

    private final DepotsEnMemoire.Etablissements registre = new DepotsEnMemoire.Etablissements();
    private final List<CompteUtilisateur> administrateurs = new ArrayList<>();
    private final Map<IdentifiantEtablissement, ContactsDeLEtablissement> contacts = new HashMap<>();
    private final Map<CleDeModule, ActivationDeModule> activations = new HashMap<>();
    private ContratDeLicence contrat;
    private ConfigurationDeFederation federation;

    private final ConsulterLaPreparation consulter = new ConsulterLaPreparation(registre,
            new ConsulterLaPreparation.Sources(new DepotContrats() {
                @Override
                public Optional<ContratDeLicence> de(IdentifiantEtablissement etablissement) {
                    return Optional.ofNullable(contrat);
                }

                @Override
                public void enregistrer(ContratDeLicence nouveau) {
                    contrat = nouveau;
                }
            }, etablissement -> List.copyOf(administrateurs), new DepotContacts() {
                @Override
                public ContactsDeLEtablissement de(IdentifiantEtablissement etablissement) {
                    return contacts.getOrDefault(etablissement, ContactsDeLEtablissement.aucun(etablissement));
                }

                @Override
                public void enregistrer(ContactsDeLEtablissement nouveaux) {
                    contacts.put(nouveaux.etablissement(), nouveaux);
                }
            }, new DepotModulesDuTenant() {
                @Override
                public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
                    return new ModulesDuTenant(etablissement, activations);
                }

                @Override
                public void enregistrer(ModulesDuTenant modules) {
                    activations.putAll(modules.activations());
                }
            }, CATALOGUE, new DepotConfigurationsDeFederation() {
                @Override
                public Optional<ConfigurationDeFederation> de(IdentifiantEtablissement etablissement) {
                    return Optional.ofNullable(federation);
                }

                @Override
                public List<ConfigurationDeFederation> actives() {
                    return federation == null ? List.of() : List.of(federation);
                }

                @Override
                public void enregistrer(ConfigurationDeFederation configuration) {
                    federation = configuration;
                }
            }, etablissement -> Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"))));

    private static CompteUtilisateur administrateur(String identifiant) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, identifiant, GASPESIE,
                "Admin " + identifiant, Set.of(Role.ROLE_TS_ADMINISTRATION), "empreinte", true), MAINTENANT);
    }

    private static ConfigurationDeFederation federation(boolean active) {
        return new ConfigurationDeFederation(GASPESIE, "Entra ID", URI.create("https://idp.exemple/gim"), "telesoin",
                new ReferenceDeSecret("env:OIDC_SECRET"), "preferred_username", List.of(), null, true, active,
                "exploitant", MAINTENANT);
    }

    private void activer(String module, LocalDate du, LocalDate au) {
        activations.put(new CleDeModule(module), new ActivationDeModule(new CleDeModule(module), du, au));
    }

    private static List<Boolean> faits(VuePreparation vue) {
        return vue.points().stream().map(VuePoint::fait).toList();
    }

    @Test
    @DisplayName("un établissement neuf, en préparation : rien n'est fait, trois points requis manquent")
    void neuf() {
        registre.enregistrer(Etablissement.preparer(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));

        VuePreparation vue = consulter.executer(EXPLOITATION, "SQ-GIM");

        assertThat(vue.code()).isEqualTo("SQ-GIM");
        assertThat(vue.etat()).isEqualTo("EN_PREPARATION");
        assertThat(vue.attendLaMiseEnService()).isTrue();
        assertThat(vue.prete()).isFalse();
        assertThat(vue.points()).extracting(VuePoint::cle)
                .containsExactly("contrat", "administrateur", "contacts", "modules", "federation");
        assertThat(vue.points()).extracting(VuePoint::requis).containsExactly(true, true, true, false, false);
        assertThat(faits(vue)).containsOnly(false);
        assertThat(vue.manquants()).containsExactly("contrat", "administrateur", "contacts");
    }

    @Test
    @DisplayName("tout fait : contrat, administrateur actif, contacts, module à venir, fédération active")
    void toutFait() {
        registre.enregistrer(Etablissement.inscrire(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));
        contrat = new ContratDeLicence(GASPESIE, "Lot 1", AUJOURD_HUI, AUJOURD_HUI.plusYears(4), 1, 0, 50, 90,
                "Canada — Québec");
        administrateurs.add(administrateur("admin.gim"));
        contacts.put(GASPESIE, new ContactsDeLEtablissement(GASPESIE, List.of(
                new ContactDEtablissement("Contrat", "Line Arsenault", "l.arsenault@sante.quebec", null))));
        activer("telesuivi", AUJOURD_HUI.plusDays(5), null);
        federation = federation(true);

        VuePreparation vue = consulter.executer(EXPLOITATION, "SQ-GIM");

        assertThat(faits(vue)).containsOnly(true);
        assertThat(vue.prete()).isTrue();
        assertThat(vue.manquants()).isEmpty();
        assertThat(vue.attendLaMiseEnService()).isFalse();
    }

    @Test
    @DisplayName("ne comptent pas : un administrateur désactivé, une fédération inactive, un module échu ou socle")
    void neComptentPas() {
        registre.enregistrer(Etablissement.preparer(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));
        CompteUtilisateur desactive = administrateur("ancien.admin");
        desactive.desactiver();
        administrateurs.add(desactive);
        federation = federation(false);
        activer("telesuivi", AUJOURD_HUI.minusDays(30), AUJOURD_HUI);
        activer("plateforme", AUJOURD_HUI.minusDays(30), null);

        assertThat(faits(consulter.executer(EXPLOITATION, "SQ-GIM"))).containsOnly(false);

        activer("telesuivi", AUJOURD_HUI.minusDays(30), AUJOURD_HUI.plusDays(1));
        assertThat(faits(consulter.executer(EXPLOITATION, "SQ-GIM")))
                .containsExactly(false, false, false, true, false);
    }

    @Test
    @DisplayName("un code inconnu est introuvable; tout autre rôle que l'exploitation est refusé")
    void refus() {
        assertThatThrownBy(() -> consulter.executer(EXPLOITATION, "SQ-XX")).isInstanceOf(RessourceIntrouvable.class)
                .satisfies(refus -> assertThat(((RefusMotive) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.application.identite.preparation-introuvable"));
        registre.enregistrer(Etablissement.preparer(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));
        ContexteAutorisation administration = new ContexteAutorisation("admin", GASPESIE, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));
        assertThatThrownBy(() -> consulter.executer(administration, "SQ-GIM")).isInstanceOf(AccesRefuse.class);
    }
}
