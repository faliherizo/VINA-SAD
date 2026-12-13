package ca.vinaitsolution.telesoin.domain.communication.sonnerie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.Set;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("Sonnerie des appels par notification poussée (US-634, ADR-0251)")
class SonnerieDesAppelsTest {

    static final IdentifiantEtablissement ETAB = IdentifiantEtablissement.capitaleNationale();
    static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    static final Instant MAINTENANT = Instant.parse("2026-12-13T15:00:00Z");
    static final String APNS = "a".repeat(64);
    static final String FCM = "fcm:" + "B".repeat(40);

    static AppareilDeSonnerie appareil(String utilisateur) {
        return new AppareilDeSonnerie(ETAB, utilisateur, USAGER, new JetonDeSonnerie(VoieDeSonnerie.FCM, FCM),
                MAINTENANT);
    }

    static Consentement consentement(String beneficiaire, IdentifiantUsager usager, IdentifiantEtablissement etab) {
        return Consentement.accorder(usager, etab, new Consentement.Beneficiaire(beneficiaire,
                new IdentifiantValeur(UUID.randomUUID()), PorteeConsentement.consultationSeule()),
                MAINTENANT.minusSeconds(60), "inf.tremblay");
    }

    @Nested
    @DisplayName("Jeton de sonnerie")
    class Jeton {

        @Test
        @DisplayName("chaque voie admet son format et refuse l'autre")
        void formats() {
            assertThat(VoieDeSonnerie.APNS_VOIP.admet(APNS)).isTrue();
            assertThat(VoieDeSonnerie.APNS_VOIP.admet("F".repeat(200))).isTrue();
            assertThat(VoieDeSonnerie.APNS_VOIP.admet("a".repeat(63))).isFalse();
            assertThat(VoieDeSonnerie.APNS_VOIP.admet(FCM)).isFalse();
            assertThat(VoieDeSonnerie.FCM.admet(FCM)).isTrue();
            assertThat(VoieDeSonnerie.FCM.admet("court")).isFalse();
            assertThat(VoieDeSonnerie.FCM.admet("x".repeat(40) + " ")).isFalse();
            assertThat(VoieDeSonnerie.FCM.admet(null)).isFalse();
        }

        @Test
        @DisplayName("un jeton sans voie ou hors format est refusé; l'aperçu ne livre que huit caractères")
        void validation() {
            assertThatThrownBy(() -> new JetonDeSonnerie(null, APNS)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nomme sa voie");
            assertThatThrownBy(() -> new JetonDeSonnerie(VoieDeSonnerie.APNS_VOIP, FCM))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("format de sa voie");
            JetonDeSonnerie jeton = new JetonDeSonnerie(VoieDeSonnerie.FCM, FCM);
            assertThat(jeton.apercu()).isEqualTo("…BBBBBBBB");
            assertThat(jeton.toString()).isEqualTo("FCM:…BBBBBBBB").doesNotContain("fcm:");
        }
    }

    @Nested
    @DisplayName("Appareil de sonnerie")
    class Appareil {

        @Test
        @DisplayName("nomme son établissement, son dossier, son jeton, sa date et une personne")
        void incomplet() {
            JetonDeSonnerie jeton = new JetonDeSonnerie(VoieDeSonnerie.FCM, FCM);
            assertThatThrownBy(() -> new AppareilDeSonnerie(null, "u", USAGER, jeton, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("établissement");
            assertThatThrownBy(() -> new AppareilDeSonnerie(ETAB, "u", null, jeton, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AppareilDeSonnerie(ETAB, "u", USAGER, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AppareilDeSonnerie(ETAB, "u", USAGER, jeton, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AppareilDeSonnerie(ETAB, null, USAGER, jeton, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("personne connectée");
            assertThatThrownBy(() -> new AppareilDeSonnerie(ETAB, " ", USAGER, jeton, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("reconnaît l'appareil de l'usager lui-même")
        void deLUsager() {
            assertThat(appareil(USAGER.toString()).estCeluiDeLUsager()).isTrue();
            assertThat(appareil("proche.lavoie").estCeluiDeLUsager()).isFalse();
        }
    }

    @Nested
    @DisplayName("Signal de sonnerie")
    class Signal {

        @Test
        @DisplayName("la charge utile ne porte que l'appel, le geste, la vidéo et l'échéance — rien de clinique")
        void chargeUtile() {
            UUID appel = UUID.randomUUID();
            SignalDeSonnerie signal = new SignalDeSonnerie(appel, SignalDeSonnerie.Geste.SONNER, true,
                    MAINTENANT.plusSeconds(120));
            assertThat(signal.chargeUtile()).containsExactly(
                    java.util.Map.entry("type", "appel"), java.util.Map.entry("appel", appel.toString()),
                    java.util.Map.entry("geste", "SONNER"), java.util.Map.entry("video", "oui"),
                    java.util.Map.entry("expireA", "2026-12-13T15:02:00Z"));
            assertThat(signal.sonne()).isTrue();
            SignalDeSonnerie taire = new SignalDeSonnerie(appel, SignalDeSonnerie.Geste.TAIRE, false, MAINTENANT);
            assertThat(taire.chargeUtile()).containsEntry("video", "non").containsEntry("geste", "TAIRE");
            assertThat(taire.sonne()).isFalse();
        }

        @Test
        @DisplayName("le reste avant l'échéance n'est jamais négatif")
        void reste() {
            SignalDeSonnerie signal = new SignalDeSonnerie(UUID.randomUUID(), SignalDeSonnerie.Geste.SONNER, false,
                    MAINTENANT.plusSeconds(90));
            assertThat(signal.resteA(MAINTENANT)).isEqualTo(Duration.ofSeconds(90));
            assertThat(signal.resteA(MAINTENANT.plusSeconds(200))).isEqualTo(Duration.ZERO);
        }

        @Test
        @DisplayName("un signal nomme son appel, son geste et son échéance")
        void incomplet() {
            assertThatThrownBy(() -> new SignalDeSonnerie(null, SignalDeSonnerie.Geste.SONNER, true, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignalDeSonnerie(UUID.randomUUID(), null, true, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignalDeSonnerie(UUID.randomUUID(), SignalDeSonnerie.Geste.TAIRE, true, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les issues se distinguent")
        void issues() {
            assertThat(new IssueDeSonnerie.Echec("saturée", true).temporaire()).isTrue();
            assertThat(new IssueDeSonnerie.JetonPerime("410").motif()).isEqualTo("410");
            assertThat(new IssueDeSonnerie.Remise()).isInstanceOf(IssueDeSonnerie.class);
        }
    }

    @Nested
    @DisplayName("Règle de sonnerie")
    class Regle {

        @ParameterizedTest
        @EnumSource(EtatAppel.class)
        @DisplayName("seul un appel ouvert sonne; tout autre état fait taire")
        void geste(EtatAppel etat) {
            assertThat(RegleDeSonnerie.geste(etat)).isEqualTo(etat == EtatAppel.OUVERT
                    ? SignalDeSonnerie.Geste.SONNER : SignalDeSonnerie.Geste.TAIRE);
        }

        @Test
        @DisplayName("seul le côté du domicile inscrit un téléphone")
        void domicile() {
            for (Role role : List.of(Role.ROLE_TS_USAGER, Role.ROLE_TS_PROCHE, Role.ROLE_TS_MILIEU_VIE)) {
                RegleDeSonnerie.exigerLeDomicile(new ContexteAutorisation("x", ETAB, Set.of(), EnumSet.of(role)));
            }
            assertThatThrownBy(() -> RegleDeSonnerie.exigerLeDomicile(new ContexteAutorisation("inf.tremblay", ETAB,
                    Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT)))).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("l'équipe répond depuis son poste");
        }

        @Test
        @DisplayName("l'usager sonne toujours, l'appelant jamais")
        void usagerEtAppelant() {
            assertThat(RegleDeSonnerie.admet(appareil(USAGER.toString()), "inf.tremblay", List.of(), MAINTENANT))
                    .isTrue();
            assertThat(RegleDeSonnerie.admet(appareil(USAGER.toString()), USAGER.toString(), List.of(), MAINTENANT))
                    .isFalse();
        }

        @Test
        @DisplayName("un proche sonne s'il tient un consentement actif sur ce dossier, dans cet établissement")
        void proche() {
            AppareilDeSonnerie proche = appareil("proche.lavoie");
            assertThat(RegleDeSonnerie.admet(proche, "inf.tremblay", List.of(), MAINTENANT)).isFalse();
            assertThat(RegleDeSonnerie.admet(proche, "inf.tremblay",
                    List.of(consentement("proche.lavoie", USAGER, ETAB)), MAINTENANT)).isTrue();
            assertThat(RegleDeSonnerie.admet(proche, "inf.tremblay",
                    List.of(consentement("proche.lavoie", IdentifiantUsager.de(UUID.randomUUID().toString()), ETAB)),
                    MAINTENANT)).as("autre dossier").isFalse();
            assertThat(RegleDeSonnerie.admet(proche, "inf.tremblay",
                    List.of(consentement("proche.lavoie", USAGER, IdentifiantEtablissement.abitibiTemiscamingue())),
                    MAINTENANT)).as("autre établissement").isFalse();
            assertThat(RegleDeSonnerie.admet(proche, "inf.tremblay",
                    List.of(consentement("autre.proche", USAGER, ETAB)), MAINTENANT)).as("autre bénéficiaire")
                    .isFalse();
            Consentement revoque = consentement("proche.lavoie", USAGER, ETAB);
            revoque.revoquer("retrait", MAINTENANT.minusSeconds(1));
            assertThat(RegleDeSonnerie.admet(proche, "inf.tremblay", List.of(revoque), MAINTENANT))
                    .as("révoqué").isFalse();
        }
    }
}
