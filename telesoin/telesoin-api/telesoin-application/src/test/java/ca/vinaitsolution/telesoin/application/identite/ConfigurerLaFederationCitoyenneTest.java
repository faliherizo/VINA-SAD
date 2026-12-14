package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.IdentiteNumeriqueEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("L'exploitation déclare l'identité numérique citoyenne d'un établissement (US-649, ADR-0264)")
class ConfigurerLaFederationCitoyenneTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-14T14:00:00Z");
    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation EXPLOITANT = new ContexteAutorisation("exploitant", SQ_CN, Set.of(),
            Set.of(Role.ROLE_TS_SUPER_ADMIN));

    private final IdentiteNumeriqueEnMemoire depot = new IdentiteNumeriqueEnMemoire();
    private final AuthentificationEnMemoire memoire = new AuthentificationEnMemoire();
    private final ConfigurerLaFederationCitoyenne configurer;

    ConfigurerLaFederationCitoyenneTest() {
        memoire.etablissements.enregistrer(Etablissement.inscrire(SQ_CN, "Capitale-Nationale", "essai", MAINTENANT));
        configurer = new ConfigurerLaFederationCitoyenne(depot, memoire.etablissements,
                reference -> "TELESOIN_OIDC_CITOYEN_SQ_CN".equals(reference.nomDeVariable())
                        ? Optional.of("secret") : Optional.empty(), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private static ConfigurerLaFederationCitoyenne.Reglage reglage(String reference, boolean active) {
        return new ConfigurerLaFederationCitoyenne.Reglage(" Identité numérique (simulée) ",
                " https://id.exemple/realms/citoyen ", "telesoin", reference, List.of(), null,
                List.of("loa1", "loa2", "loa3"), "loa2", active);
    }

    @Test
    @DisplayName("désactivée par défaut : rien de déclaré, rien d'offert")
    void parDefaut() {
        ConfigurerLaFederationCitoyenne.VueFederationCitoyenne vue = configurer.consulter(EXPLOITANT, "SQ-CN");
        assertThat(vue.configure()).isFalse();
        assertThat(vue.active()).isFalse();
        assertThat(vue.niveauxDeGarantie()).isEmpty();
        assertThat(depot.actives()).isEmpty();
    }

    @Test
    @DisplayName("enregistrée, signée, relue; le secret n'est qu'une référence, dite fournie ou non")
    void enregistree() {
        ConfigurerLaFederationCitoyenne.VueFederationCitoyenne vue = configurer.enregistrer(EXPLOITANT, "SQ-CN",
                reglage("env:TELESOIN_OIDC_CITOYEN_SQ_CN", true));

        assertThat(vue.configure()).isTrue();
        assertThat(vue.libelle()).isEqualTo("Identité numérique (simulée)");
        assertThat(vue.emetteur()).isEqualTo("https://id.exemple/realms/citoyen");
        assertThat(vue.referenceDuSecret()).isEqualTo("env:TELESOIN_OIDC_CITOYEN_SQ_CN");
        assertThat(vue.secretDisponible()).isTrue();
        assertThat(vue.niveauxDeGarantie()).containsExactly("loa1", "loa2", "loa3");
        assertThat(vue.garantieMinimale()).isEqualTo("loa2");
        assertThat(vue.modifieePar()).isEqualTo("exploitant");
        assertThat(vue.modifieeA()).isEqualTo(MAINTENANT);
        assertThat(configurer.consulter(EXPLOITANT, "SQ-CN")).isEqualTo(vue);
        assertThat(depot.actives()).hasSize(1);

        assertThat(configurer.enregistrer(EXPLOITANT, "SQ-CN", reglage("env:AUTRE_VARIABLE", false))
                .secretDisponible()).isFalse();
    }

    @Test
    @DisplayName("refusée : hors super-administration, établissement inconnu, réglage vide, émetteur ou secret invalide")
    void refus() {
        ContexteAutorisation administration = new ContexteAutorisation("adm.roy", SQ_CN, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));
        assertThatThrownBy(() -> configurer.consulter(administration, "SQ-CN")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> configurer.consulter(EXPLOITANT, "SQ-ZZ")).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN", null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN", reglage(null, true)))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN",
                new ConfigurerLaFederationCitoyenne.Reglage("Citoyen", "https://id exemple/ invalide", "telesoin",
                        "env:TELESOIN_OIDC_CITOYEN_SQ_CN", List.of(), null, List.of("loa1"), "loa1", true)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("adresse valide");
        assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN",
                new ConfigurerLaFederationCitoyenne.Reglage("Citoyen", null, "telesoin",
                        "env:TELESOIN_OIDC_CITOYEN_SQ_CN", List.of(), null, List.of("loa1"), "loa1", true)))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(depot.actives()).isEmpty();
    }
}
