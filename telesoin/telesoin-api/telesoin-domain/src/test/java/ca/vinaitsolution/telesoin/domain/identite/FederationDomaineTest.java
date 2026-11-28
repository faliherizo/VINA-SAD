package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Fédération d'identité — domaine (devis 18.1, 18.2, 18.3, 18.12)")
class FederationDomaineTest {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("SQ-AT");
    private static final Instant T0 = Instant.parse("2026-11-18T14:00:00Z");
    private static final String ALEA = "a".repeat(43);
    private static final ReferenceDeSecret SECRET = new ReferenceDeSecret("env:OIDC_SECRET_SQ_AT");

    static ConfigurationDeFederation configuration(String emetteur, List<String> portees, String approbation) {
        return new ConfigurationDeFederation(ETABLISSEMENT, " Entra ID du CISSS ", URI.create(emetteur), " client ",
                SECRET, " preferred_username ", portees, approbation, false, true, "exploitant", T0);
    }

    @Nested
    @DisplayName("référence de secret")
    class Secret {

        @Test
        @DisplayName("désigne une variable d'environnement, jamais une valeur")
        void forme() {
            assertThat(new ReferenceDeSecret(" env:OIDC_SECRET ").nomDeVariable()).isEqualTo("OIDC_SECRET");
        }

        @ParameterizedTest
        @ValueSource(strings = {"s3cr3t-colle-par-erreur", "env:minuscule", "vault:chemin", "env:AB", ""})
        @DisplayName("refuse tout ce qui ressemble à un secret collé")
        void refus(String valeur) {
            assertThatThrownBy(() -> new ReferenceDeSecret(valeur)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse l'absence de référence")
        void absente() {
            assertThatThrownBy(() -> new ReferenceDeSecret(null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("configuration d'un fournisseur")
    class Configuration {

        @Test
        @DisplayName("minimisation : « openid » seul par défaut, nettoyé de ses doublons")
        void minimale() {
            ConfigurationDeFederation configuration = configuration("https://login.exemple/tenant/v2.0",
                    List.of("openid", " openid "), null);
            assertThat(configuration.porteesDemandees()).isEqualTo("openid");
            assertThat(configuration.libelle()).isEqualTo("Entra ID du CISSS");
            assertThat(configuration.identifiantClient()).isEqualTo("client");
            assertThat(configuration.revendicationDIdentifiant()).isEqualTo("preferred_username");
            assertThat(configuration.approbationDesAttributs()).isNull();
            assertThat(configuration("https://login.exemple", null, " ").portees()).isEmpty();
        }

        @Test
        @DisplayName("une portée de plus exige la référence de l'approbation de l'organisme")
        void attributsApprouves() {
            assertThatThrownBy(() -> configuration("https://login.exemple", List.of("email"), null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("approbation");
            ConfigurationDeFederation approuvee = configuration("https://login.exemple", List.of("email", "profile"),
                    " Décision DSI 2026-14 ");
            assertThat(approuvee.porteesDemandees()).isEqualTo("openid email profile");
            assertThat(approuvee.approbationDesAttributs()).isEqualTo("Décision DSI 2026-14");
        }

        @ParameterizedTest
        @ValueSource(strings = {"http://login.exemple", "ftp://login.exemple", "https://login.exemple?x=1",
                "https://login.exemple#a", "/relative"})
        @DisplayName("l'émetteur se joint en HTTPS, adresse absolue sans requête")
        void emetteurRefuse(String emetteur) {
            assertThatThrownBy(() -> configuration(emetteur, List.of(), null)).isInstanceOf(RegleMetierViolee.class);
        }

        @ParameterizedTest
        @ValueSource(strings = {"https://login.microsoftonline.com/common/v2.0",
                "https://login.microsoftonline.com/organizations/v2.0", "https://login.microsoftonline.com/Consumers",
                "https://login.microsoftonline.com//common/v2.0"})
        @DisplayName("ADR-0158 — une autorité multi-locataire d'Entra ID n'est pas l'émetteur d'un établissement")
        void emetteurMultiLocataire(String emetteur) {
            assertThatThrownBy(() -> configuration(emetteur, List.of(), null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("multi-locataire");
        }

        @ParameterizedTest
        @ValueSource(strings = {"https://login.microsoftonline.com/0a1b2c3d-0000-4000-8000-00000000c155/v2.0",
                "https://login.exemple", "https://idp.exemple/commonwealth", "https://idp.exemple/realms/common-sq"})
        @DisplayName("ADR-0158 — l'émetteur d'un locataire, ou un chemin qui ne fait que ressembler, est admis")
        void emetteurDUnLocataire(String emetteur) {
            assertThat(configuration(emetteur, List.of(), null).emetteur()).hasToString(emetteur);
        }

        @ParameterizedTest
        @ValueSource(strings = {"http://localhost:8089/realms/essai", "http://127.0.0.1:9000"})
        @DisplayName("HTTP n'est admis que sur la machine elle-même (essais, développement)")
        void emetteurLocal(String emetteur) {
            assertThat(configuration(emetteur, List.of(), null).emetteur()).hasToString(emetteur);
        }

        @Test
        @DisplayName("refuse les champs manquants ou mal formés")
        void champs() {
            URI emetteur = URI.create("https://login.exemple");
            assertThatThrownBy(() -> new ConfigurationDeFederation(null, "L", emetteur, "c", SECRET, "sub", List.of(),
                    null, false, true, "x", T0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L", emetteur, "c", null, "sub",
                    List.of(), null, false, true, "x", T0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L", emetteur, "c", SECRET, "sub",
                    List.of(), null, false, true, " ", T0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L", emetteur, "c", SECRET, "sub",
                    List.of(), null, false, true, "x", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, null, emetteur, "c", SECRET, "sub",
                    List.of(), null, false, true, "x", T0)).hasMessageContaining("libellé");
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L".repeat(81), emetteur, "c",
                    SECRET, "sub", List.of(), null, false, true, "x", T0)).hasMessageContaining("libellé");
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L", null, "c", SECRET, "sub",
                    List.of(), null, false, true, "x", T0)).hasMessageContaining("émetteur");
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L", URI.create("https:///x"), "c",
                    SECRET, "sub", List.of(), null, false, true, "x", T0)).hasMessageContaining("émetteur");
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L", emetteur, null, SECRET, "sub",
                    List.of(), null, false, true, "x", T0)).hasMessageContaining("client");
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L", emetteur, "c".repeat(256),
                    SECRET, "sub", List.of(), null, false, true, "x", T0)).hasMessageContaining("client");
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L", emetteur, "c", SECRET, null,
                    List.of(), null, false, true, "x", T0)).hasMessageContaining("revendication");
            assertThatThrownBy(() -> new ConfigurationDeFederation(ETABLISSEMENT, "L", emetteur, "c", SECRET,
                    "nom avec espace", List.of(), null, false, true, "x", T0)).hasMessageContaining("revendication");
            assertThatThrownBy(() -> configuration("https://login.exemple", Arrays.asList("email", null), "ok"))
                    .hasMessageContaining("Portée invalide");
            assertThatThrownBy(() -> configuration("https://login.exemple", List.of("a b"), "ok"))
                    .hasMessageContaining("Portée invalide");
        }
    }

    @Nested
    @DisplayName("demande de fédération")
    class Demande {

        private DemandeDeFederation demande(Invite invite, String compte) {
            return new DemandeDeFederation(ETABLISSEMENT, ALEA, "n".repeat(43), "v".repeat(43), invite, T0, compte);
        }

        @Test
        @DisplayName("vit dix minutes, pas une seconde avant sa création")
        void validite() {
            DemandeDeFederation demande = demande(Invite.CONNEXION, null);
            assertThat(demande.estValableA(T0)).isTrue();
            assertThat(demande.estValableA(T0.plus(Duration.ofMinutes(10)).minusMillis(1))).isTrue();
            assertThat(demande.estValableA(T0.plus(Duration.ofMinutes(10)))).isFalse();
            assertThat(demande.estValableA(T0.minusSeconds(1))).isFalse();
        }

        @Test
        @DisplayName("l'état concorde à l'identique, et seulement ainsi")
        void etat() {
            DemandeDeFederation demande = demande(Invite.CONNEXION, null);
            assertThat(demande.concordeAvec(ALEA)).isTrue();
            assertThat(demande.concordeAvec(ALEA + "b")).isFalse();
            assertThat(demande.concordeAvec(null)).isFalse();
        }

        @Test
        @DisplayName("la réauthentification attend le compte de la session, la connexion aucun")
        void compteAttendu() {
            assertThat(demande(Invite.REAUTHENTIFICATION, "inf.essai").compteAttendu()).isEqualTo("inf.essai");
            assertThatThrownBy(() -> demande(Invite.CONNEXION, "inf.essai")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> demande(Invite.REAUTHENTIFICATION, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse un état, un nonce ou un vérificateur trop prévisibles")
        void alea() {
            String v = "v".repeat(43);
            String n = "n".repeat(43);
            assertThatThrownBy(() -> new DemandeDeFederation(null, ALEA, n, v, Invite.CONNEXION, T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeFederation(ETABLISSEMENT, ALEA, n, v, null, T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeFederation(ETABLISSEMENT, ALEA, n, v, Invite.CONNEXION, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeFederation(ETABLISSEMENT, null, n, v, Invite.CONNEXION, T0, null))
                    .hasMessageContaining("nonce");
            assertThatThrownBy(() -> new DemandeDeFederation(ETABLISSEMENT, "court", n, v, Invite.CONNEXION, T0, null))
                    .hasMessageContaining("nonce");
            assertThatThrownBy(() -> new DemandeDeFederation(ETABLISSEMENT, ALEA, null, v, Invite.CONNEXION, T0, null))
                    .hasMessageContaining("nonce");
            assertThatThrownBy(() -> new DemandeDeFederation(ETABLISSEMENT, ALEA, "court", v, Invite.CONNEXION, T0,
                    null)).hasMessageContaining("nonce");
            assertThatThrownBy(() -> new DemandeDeFederation(ETABLISSEMENT, ALEA, n, null, Invite.CONNEXION, T0, null))
                    .hasMessageContaining("PKCE");
            assertThatThrownBy(() -> new DemandeDeFederation(ETABLISSEMENT, ALEA, n, "v+".repeat(30),
                    Invite.CONNEXION, T0, null)).hasMessageContaining("PKCE");
        }
    }

    @Test
    @DisplayName("identité attestée : identifiant normalisé et obligatoire")
    void identiteAttestee() {
        IdentiteAttestee identite = new IdentiteAttestee(" Inf.Essai@CISSS.qc.ca ", SUJET, null, true);
        assertThat(identite.identifiant()).isEqualTo("inf.essai@cisss.qc.ca");
        assertThat(identite.sujet()).isEqualTo(SUJET);
        assertThat(identite.instantDAuthentification()).isEmpty();
        assertThat(new IdentiteAttestee("x", SUJET, T0, false).instantDAuthentification()).contains(T0);
        assertThatThrownBy(() -> new IdentiteAttestee(" ", SUJET, null, false)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new IdentiteAttestee(null, SUJET, null, false)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new IdentiteAttestee("x", null, null, false)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("sujet");
    }

    private static final SujetInstitutionnel SUJET = new SujetInstitutionnel(
            "https://login.microsoftonline.com/0a1b2c3d-0000-4000-8000-00000000c155/v2.0", "AAAAAAAAAAAAAAAAAAAAAIkzqFVrSaSaFHy782bbtaQ");

    @Nested
    @DisplayName("ADR-0158 — sujet stable et liaison au compte")
    class SujetEtLiaison {

        @Test
        @DisplayName("le sujet se compare tel quel : sa casse distingue deux personnes")
        void casse() {
            SujetInstitutionnel minuscules = new SujetInstitutionnel(SUJET.emetteur(), SUJET.sujet().toLowerCase());
            assertThat(minuscules).isNotEqualTo(SUJET);
            assertThat(new SujetInstitutionnel(SUJET.emetteur(), SUJET.sujet())).isEqualTo(SUJET);
        }

        @Test
        @DisplayName("émetteur et sujet sont obligatoires et bornés")
        void bornes() {
            assertThat(new SujetInstitutionnel("e".repeat(512), "s".repeat(255)).sujet()).hasSize(255);
            assertThatThrownBy(() -> new SujetInstitutionnel(null, "s")).hasMessageContaining("émetteur");
            assertThatThrownBy(() -> new SujetInstitutionnel(" ", "s")).hasMessageContaining("émetteur");
            assertThatThrownBy(() -> new SujetInstitutionnel("e".repeat(513), "s")).hasMessageContaining("émetteur");
            assertThatThrownBy(() -> new SujetInstitutionnel("e", null)).hasMessageContaining("255");
            assertThatThrownBy(() -> new SujetInstitutionnel("e", " ")).hasMessageContaining("255");
            assertThatThrownBy(() -> new SujetInstitutionnel("e", "s".repeat(256))).hasMessageContaining("255");
        }

        @Test
        @DisplayName("une liaison désigne son sujet, et non le même compte sous un autre sujet")
        void liaison() {
            LiaisonInstitutionnelle liaison = new LiaisonInstitutionnelle(ETABLISSEMENT, SUJET, "inf.essai", T0);
            assertThat(liaison.designe(SUJET)).isTrue();
            assertThat(liaison.designe(new SujetInstitutionnel(SUJET.emetteur(), "autre-personne"))).isFalse();
            assertThat(liaison.designe(new SujetInstitutionnel("https://autre.exemple", SUJET.sujet()))).isFalse();
        }

        @Test
        @DisplayName("une liaison incomplète est refusée")
        void liaisonIncomplete() {
            assertThatThrownBy(() -> new LiaisonInstitutionnelle(null, SUJET, "c", T0)).hasMessageContaining("liaison");
            assertThatThrownBy(() -> new LiaisonInstitutionnelle(ETABLISSEMENT, null, "c", T0))
                    .hasMessageContaining("liaison");
            assertThatThrownBy(() -> new LiaisonInstitutionnelle(ETABLISSEMENT, SUJET, null, T0))
                    .hasMessageContaining("liaison");
            assertThatThrownBy(() -> new LiaisonInstitutionnelle(ETABLISSEMENT, SUJET, " ", T0))
                    .hasMessageContaining("liaison");
            assertThatThrownBy(() -> new LiaisonInstitutionnelle(ETABLISSEMENT, SUJET, "c", null))
                    .hasMessageContaining("liaison");
        }
    }

    @Test
    @DisplayName("un refus d'attestation porte son motif pour le journal")
    void refus() {
        AttestationRefusee refus = new AttestationRefusee(AttestationRefusee.Motif.SIGNATURE_INVALIDE);
        assertThat(refus.motif()).isEqualTo(AttestationRefusee.Motif.SIGNATURE_INVALIDE);
        assertThat(refus).hasMessageContaining("SIGNATURE_INVALIDE");
        assertThat(new ConnexionInstitutionnelleExigee()).hasMessageContaining("connexion institutionnelle");
    }

    @Nested
    @DisplayName("accès local autorisé")
    class AccesLocal {

        private AccesLocalAutorise acces(String justification, Instant revoirAvant) {
            return new AccesLocalAutorise(ETABLISSEMENT, " Admin.Urgence ", MotifDAccesLocal.URGENCE, justification,
                    "exploitant", T0, revoirAvant);
        }

        @Test
        @DisplayName("vaut jusqu'à sa date de revue, et plus après")
        void echeance() {
            AccesLocalAutorise acces = acces(" Bris de glace — procédure PAM ", T0.plus(Duration.ofDays(90)));
            assertThat(acces.compte()).isEqualTo("admin.urgence");
            assertThat(acces.justification()).isEqualTo("Bris de glace — procédure PAM");
            assertThat(acces.estEnVigueurA(T0.plus(Duration.ofDays(89)))).isTrue();
            assertThat(acces.estEnVigueurA(T0.plus(Duration.ofDays(90)))).isFalse();
        }

        @Test
        @DisplayName("se justifie par écrit, et se revoit dans l'année")
        void contraintes() {
            assertThatThrownBy(() -> acces(" ", T0.plusSeconds(60))).hasMessageContaining("justifie");
            assertThatThrownBy(() -> acces(null, T0.plusSeconds(60))).hasMessageContaining("justifie");
            assertThatThrownBy(() -> acces("ok", T0)).hasMessageContaining("année");
            assertThatThrownBy(() -> acces("ok", T0.plus(Duration.ofDays(367)))).hasMessageContaining("année");
            assertThatThrownBy(() -> acces("ok", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesLocalAutorise(null, "a", MotifDAccesLocal.URGENCE, "ok", "x", T0,
                    T0.plusSeconds(1))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesLocalAutorise(ETABLISSEMENT, " ", MotifDAccesLocal.URGENCE, "ok", "x",
                    T0, T0.plusSeconds(1))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesLocalAutorise(ETABLISSEMENT, "a", null, "ok", "x", T0,
                    T0.plusSeconds(1))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesLocalAutorise(ETABLISSEMENT, "a", MotifDAccesLocal.EXPLOITATION, "ok",
                    null, T0, T0.plusSeconds(1))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesLocalAutorise(ETABLISSEMENT, "a", MotifDAccesLocal.CONTINUITE, "ok",
                    "x", null, T0.plusSeconds(1))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesLocalAutorise(ETABLISSEMENT, null, MotifDAccesLocal.CONTINUITE, "ok",
                    "x", T0, T0.plusSeconds(1))).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
