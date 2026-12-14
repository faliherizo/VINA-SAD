package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Identité numérique citoyenne (SQIN) — domaine (US-649, ADR-0264; devis 18.1, 18.2, 18.4, 18.12)")
class FederationCitoyenneTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-12-14T14:00:00Z");
    private static final URI EMETTEUR = URI.create("https://id.exemple/realms/citoyen");
    private static final ReferenceDeSecret SECRET = new ReferenceDeSecret("env:TELESOIN_OIDC_CITOYEN_SQ_CN");
    private static final EchelleDeGarantie ECHELLE = new EchelleDeGarantie(List.of(" loa1 ", "loa2", "loa3"));
    private static final SujetInstitutionnel SUJET = new SujetInstitutionnel(EMETTEUR.toString(), "c1t0yen-0001");

    static FederationCitoyenne federation(boolean active) {
        return FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(ICI, "Identité numérique (simulée)",
                EMETTEUR, "telesoin", SECRET, List.of(), null, active), ECHELLE, " loa2 ", "exploitant", T0);
    }

    private static ConfigurationDeFederation fournisseur(String revendication, boolean mfa, LocataireEntra locataire,
                                                         boolean groupes) {
        return new ConfigurationDeFederation(ICI, "Citoyen", EMETTEUR, "telesoin", SECRET, revendication, List.of(),
                "AP-2026-01", mfa, true, "exploitant", T0, MethodeDAuthentificationDuClient.SECRET_PARTAGE, locataire,
                groupes);
    }

    private static IdentiteAttestee attestee(String garantie) {
        return new IdentiteAttestee("c1t0yen-0001", SUJET, T0, false, null, garantie);
    }

    @Nested
    @DisplayName("échelle de garantie")
    class Echelle {

        @Test
        @DisplayName("du plus faible au plus élevé : un niveau atteint le minimum s'il est au moins aussi haut")
        void ordre() {
            assertThat(ECHELLE.niveaux()).containsExactly("loa1", "loa2", "loa3");
            assertThat(ECHELLE.atteint("loa3", "loa2")).isTrue();
            assertThat(ECHELLE.atteint("loa2", "loa2")).isTrue();
            assertThat(ECHELLE.atteint("loa1", "loa2")).isFalse();
        }

        @Test
        @DisplayName("refus par défaut : un niveau absent ou que l'échelle ne nomme pas n'atteint rien")
        void inconnu() {
            assertThat(ECHELLE.atteint(null, "loa1")).isFalse();
            assertThat(ECHELLE.atteint("loa9", "loa1")).isFalse();
            assertThat(ECHELLE.nomme("loa9")).isFalse();
        }

        @Test
        @DisplayName("se conserve en texte et se relit à l'identique")
        void texte() {
            assertThat(ECHELLE.enTexte()).isEqualTo("loa1 loa2 loa3");
            assertThat(EchelleDeGarantie.lue("  loa1   loa2 loa3 ")).isEqualTo(ECHELLE);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "  ", "loa1 loa1", "a b c d e f g h i"})
        @DisplayName("de 1 à 8 niveaux distincts")
        void bornes(String texte) {
            assertThatThrownBy(() -> EchelleDeGarantie.lue(texte)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("1 à 8 niveaux distincts");
        }

        @Test
        @DisplayName("aucune échelle sans niveaux, ni nulle")
        void nulle() {
            assertThatThrownBy(() -> new EchelleDeGarantie(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> EchelleDeGarantie.lue(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un niveau est une valeur sans espace d'au plus 128 caractères")
        void niveauInvalide() {
            assertThatThrownBy(() -> new EchelleDeGarantie(Arrays.asList("loa1", null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Niveau de garantie invalide");
            assertThatThrownBy(() -> new EchelleDeGarantie(List.of("niveau élevé")))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EchelleDeGarantie(List.of("x".repeat(129))))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new EchelleDeGarantie(List.of("urn:vina:sqin-simule:garantie#3")).niveaux()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("configuration par établissement, pour le public citoyen")
    class Configuration {

        @Test
        @DisplayName("le sujet seul identifie, sans MFA exigée, locataire ni groupes; le minimum est nettoyé")
        void declaree() {
            FederationCitoyenne federation = federation(true);
            assertThat(federation.etablissement()).isEqualTo(ICI);
            assertThat(federation.active()).isTrue();
            assertThat(federation.garantieMinimale()).isEqualTo("loa2");
            assertThat(federation.fournisseur().revendicationDIdentifiant()).isEqualTo("sub");
            assertThat(federation.fournisseur().porteesDemandees()).isEqualTo("openid");
            assertThat(federation.fournisseur().mfaExigeeDuFournisseur()).isFalse();
            assertThat(federation(false).active()).isFalse();
        }

        @Test
        @DisplayName("hérite des gardes OpenID Connect du personnel : HTTPS, référence de secret, portées approuvées")
        void gardesOidc() {
            assertThatThrownBy(() -> FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(ICI, "Citoyen",
                    URI.create("http://id.exemple/realms/citoyen"), "telesoin", SECRET, List.of(), null, true), ECHELLE,
                    "loa2", "exploitant", T0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(ICI, "Citoyen",
                    EMETTEUR, "telesoin", SECRET, List.of("profile"), null, true), ECHELLE, "loa2", "exploitant", T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le minimum est l'un des niveaux de l'échelle")
        void minimumHorsEchelle() {
            ConfigurationDeFederation fournisseur = fournisseur("sub", false, null, false);
            assertThatThrownBy(() -> new FederationCitoyenne(fournisseur, ECHELLE, "loa9"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("l'un des niveaux");
            assertThatThrownBy(() -> new FederationCitoyenne(fournisseur, ECHELLE, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("nomme son fournisseur et son échelle")
        void incomplete() {
            assertThatThrownBy(() -> new FederationCitoyenne(null, ECHELLE, "loa2"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("échelle de garantie");
            ConfigurationDeFederation fournisseur = fournisseur("sub", false, null, false);
            assertThatThrownBy(() -> new FederationCitoyenne(fournisseur, null, "loa2"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une revendication nominative, la MFA du personnel, un locataire ou les groupes")
        void sujetSeul() {
            LocataireEntra locataire = new LocataireEntra("5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d");
            for (ConfigurationDeFederation fournisseur : List.of(fournisseur("preferred_username", false, null, false),
                    fournisseur("sub", true, null, false), fournisseur("sub", false, locataire, false),
                    fournisseur("sub", false, null, true))) {
                assertThatThrownBy(() -> new FederationCitoyenne(fournisseur, ECHELLE, "loa2"))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sujet seul");
            }
        }

        @Test
        @DisplayName("garantie attestée : tient lieu du second facteur seulement si elle atteint le minimum")
        void garantie() {
            FederationCitoyenne federation = federation(true);
            assertThat(federation.garantieSuffisante(attestee("loa3"))).isTrue();
            assertThat(federation.garantieSuffisante(attestee("loa2"))).isTrue();
            assertThat(federation.garantieSuffisante(attestee("loa1"))).isFalse();
            assertThat(federation.garantieSuffisante(attestee(null))).isFalse();
        }
    }

    @Nested
    @DisplayName("identité attestée : le niveau de garantie (acr)")
    class Attestee {

        @Test
        @DisplayName("nettoyé, et non retenu s'il est vide ou démesuré")
        void garantie() {
            assertThat(attestee(" loa2 ").garantie()).isEqualTo("loa2");
            assertThat(attestee(" ").garantie()).isNull();
            assertThat(attestee("x".repeat(129)).garantie()).isNull();
            assertThat(attestee("x".repeat(128)).garantie()).hasSize(128);
            assertThat(new IdentiteAttestee("id", SUJET, T0, true, null).garantie()).isNull();
            assertThat(new IdentiteAttestee("id", SUJET, T0, true).garantie()).isNull();
        }
    }

    @Nested
    @DisplayName("liaison à l'identité numérique")
    class Liaison {

        @Test
        @DisplayName("nomme son établissement, l'identité, le compte et l'instant")
        void complete() {
            LiaisonALIdentiteNumerique liaison = new LiaisonALIdentiteNumerique(ICI, SUJET, "u7kq-3mpx-9w", T0);
            assertThat(liaison.compte()).isEqualTo("u7kq-3mpx-9w");
            assertThatThrownBy(() -> new LiaisonALIdentiteNumerique(null, SUJET, "c", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new LiaisonALIdentiteNumerique(ICI, null, "c", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new LiaisonALIdentiteNumerique(ICI, SUJET, null, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new LiaisonALIdentiteNumerique(ICI, SUJET, " ", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new LiaisonALIdentiteNumerique(ICI, SUJET, "c", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("refus typés et traduisibles : garantie insuffisante, identité non liée ou déjà liée, non offerte")
    void refus() {
        assertThat(new GarantieDIdentiteInsuffisante()).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("niveau de garantie");
        assertThat(new IdentiteNumeriqueNonLiee()).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("Activez d'abord");
        assertThat(new IdentiteNumeriqueDejaLiee()).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("déjà liée");
        assertThat(new IdentiteNumeriqueNonOfferte()).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("n'offre pas");
        assertThat(new GarantieDIdentiteInsuffisante().motif().orElseThrow().cle())
                .isEqualTo("refus.domaine.identite.garantie-d-identite-insuffisante");
    }
}
