package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ReglagesDesModulesEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeFonctionnalite;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.FonctionnaliteNonOfferte;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Garde des fonctionnalités retirables d'un module (US-567, ADR-0167)")
class GardeDesFonctionnalitesTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-03-17T15:00:00Z"), ZoneOffset.UTC);
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final CleDeModule COMMUNICATION = new CleDeModule("communication");
    private static final CleDeFonctionnalite MESSAGERIE = new CleDeFonctionnalite(COMMUNICATION, "messagerieUsager");
    private static final CleDeFonctionnalite APPELS = new CleDeFonctionnalite(COMMUNICATION, "appelsVideo");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
            DescripteurDeModule.declarer("communication", "1", Set.of("plateforme"), Set.of("communication"), false)
                    .avecFonctionnalites("messagerieUsager", "appelsVideo"),
            DescripteurDeModule.declarer("education", "1", Set.of("plateforme"), Set.of("education"), false)));

    private final Map<IdentifiantEtablissement, ModulesDuTenant> etats = new HashMap<>();
    private final DepotModulesDuTenant modules = new DepotModulesDuTenant() {
        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return etats.getOrDefault(etablissement, ModulesDuTenant.aucun(etablissement));
        }

        @Override
        public void enregistrer(ModulesDuTenant tenant) {
            etats.put(tenant.etablissement(), tenant);
        }
    };
    private final ReglagesDesModulesEnMemoire reglages = new ReglagesDesModulesEnMemoire();
    private final GardeDesFonctionnalites garde = new GardeDesFonctionnalites(
            new GardeDesModules(CATALOGUE, modules, vise -> HORLOGE), CATALOGUE, reglages);
    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", GIM, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    @BeforeEach
    void activerLaCommunication() {
        modules.enregistrer(modules.de(GIM).activer(COMMUNICATION, LocalDate.parse("2027-03-01"), CATALOGUE));
    }

    private void retirer(String... reglagesRetires) {
        TreeMap<String, String> valeurs = new TreeMap<>();
        for (String reglage : reglagesRetires) {
            valeurs.put(reglage, "false");
        }
        reglages.enregistrer(GIM, new ConfigurationDeModule(COMMUNICATION, valeurs),
                new SignatureDeVersion("exploitation", HORLOGE.instant()));
    }

    @Test
    @DisplayName("offerte par défaut : rien ne change pour l'établissement qui ne la retire pas")
    void offerteParDefaut() {
        assertThat(garde.estOfferte(pilote, MESSAGERIE)).isTrue();
        assertThatCode(() -> garde.exigerOfferte(pilote, MESSAGERIE)).doesNotThrowAnyException();
        assertThat(garde.offertes(pilote)).containsExactly(APPELS, MESSAGERIE);
    }

    @Test
    @DisplayName("retirée dans les réglages du module : introuvable, les autres fonctionnalités restent")
    void retiree() {
        retirer("fonctionnaliteMessagerieUsager");

        assertThat(garde.estOfferte(pilote, MESSAGERIE)).isFalse();
        assertThat(garde.estOfferte(pilote, APPELS)).isTrue();
        assertThatThrownBy(() -> garde.exigerOfferte(pilote, MESSAGERIE))
                .isInstanceOf(FonctionnaliteNonOfferte.class)
                .satisfies(refus -> assertThat(((FonctionnaliteNonOfferte) refus).fonctionnalite())
                        .isEqualTo(MESSAGERIE));
        assertThat(garde.offertes(pilote)).containsExactly(APPELS);
    }

    @Test
    @DisplayName("son module inactif : aucune de ses fonctionnalités n'est offerte")
    void moduleInactif() {
        etats.clear();

        assertThat(garde.estOfferte(pilote, MESSAGERIE)).isFalse();
        assertThat(garde.offertes(pilote)).isEmpty();
    }

    @Test
    @DisplayName("une fonctionnalité que son module ne déclare pas est une erreur de programmation")
    void nonDeclaree() {
        assertThatThrownBy(() -> garde.estOfferte(pilote, new CleDeFonctionnalite(COMMUNICATION, "inconnue")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("communication.inconnue");
    }
}
