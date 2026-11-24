package ca.vinaitsolution.telesoin.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Notifications poussées : texte minimisé, boîte d'envoi, reprise à délai croissant (critères 6.5 et 6.7, ADR-0095). */
@DisplayName("Notifications poussées (critères 6.5 et 6.7, ADR-0095)")
class NotificationsPousseesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-24T14:00:00Z");
    private static final PolitiqueDeReprise REPRISE = new PolitiqueDeReprise(Duration.ofSeconds(30),
            Duration.ofMinutes(2), 4);

    static NotificationPoussee notification(Canal canal) {
        return new NotificationPoussee(UUID.randomUUID(), ICI, "inf.a", SujetDeNotification.TOURNEE_MODIFIEE, canal,
                "TOURNEE_MODIFIEE:avis:1:inf.a", MAINTENANT);
    }

    @Nested
    @DisplayName("Sujet et contenu")
    class Sujet {

        @ParameterizedTest
        @EnumSource(SujetDeNotification.class)
        @DisplayName("le texte est fixé par le sujet, court, sans nom ni chiffre, et ouvre un écran de l'application")
        void texteMinimise(SujetDeNotification sujet) {
            assertThat(sujet.titre()).isNotBlank().hasSizeLessThan(60).doesNotContainPattern("\\d");
            assertThat(sujet.corps()).isNotBlank().hasSizeLessThan(80).doesNotContainPattern("\\d");
            assertThat(sujet.lien()).startsWith("/").doesNotContain("?");
        }

        @Test
        @DisplayName("le paramètre de chaque sujet et canal se nomme d'après eux; les défauts diffèrent par sujet")
        void parametresEtDefauts() {
            assertThat(SujetDeNotification.TOURNEE_MODIFIEE.parametre(Canal.MOBILE))
                    .isEqualTo("notificationTourneeModifieeMobile");
            assertThat(SujetDeNotification.INTERVENTION_A_PLANIFIER.parametre(Canal.APPLICATION))
                    .isEqualTo("notificationInterventionAPlanifierApplication");
            assertThat(Arrays.stream(Canal.values()).filter(SujetDeNotification.TOURNEE_MODIFIEE::diffuseParDefaut))
                    .containsExactly(Canal.APPLICATION, Canal.MOBILE);
            assertThat(Arrays.stream(Canal.values())
                    .filter(SujetDeNotification.INTERVENTION_A_PLANIFIER::diffuseParDefaut))
                    .containsExactly(Canal.APPLICATION);
        }

        @Test
        @DisplayName("la notification rend le texte et l'écran de son sujet")
        void notificationRendLeSujet() {
            NotificationPoussee notification = notification(Canal.MOBILE);

            assertThat(notification.titre()).isEqualTo("Votre tournée a changé");
            assertThat(notification.corps()).isEqualTo("Ouvrez Télésoin pour voir vos interventions à jour.");
            assertThat(notification.lien()).isEqualTo("/agenda");
        }

        @Test
        @DisplayName("une notification nomme son établissement, son destinataire, son sujet, son canal et sa clé")
        void invariants() {
            UUID id = UUID.randomUUID();
            SujetDeNotification sujet = SujetDeNotification.TOURNEE_MODIFIEE;
            assertThatThrownBy(() -> new NotificationPoussee(null, ICI, "a", sujet, Canal.MOBILE, "c", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NotificationPoussee(id, null, "a", sujet, Canal.MOBILE, "c", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NotificationPoussee(id, ICI, "a", null, Canal.MOBILE, "c", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NotificationPoussee(id, ICI, "a", sujet, null, "c", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NotificationPoussee(id, ICI, "a", sujet, Canal.MOBILE, "c", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NotificationPoussee(id, ICI, null, sujet, Canal.MOBILE, "c", MAINTENANT))
                    .hasMessageContaining("destinataire");
            assertThatThrownBy(() -> new NotificationPoussee(id, ICI, " ", sujet, Canal.MOBILE, "c", MAINTENANT))
                    .hasMessageContaining("destinataire");
            assertThatThrownBy(() -> new NotificationPoussee(id, ICI, "a", sujet, Canal.MOBILE, null, MAINTENANT))
                    .hasMessageContaining("clé");
            assertThatThrownBy(() -> new NotificationPoussee(id, ICI, "a", sujet, Canal.MOBILE, " ", MAINTENANT))
                    .hasMessageContaining("clé");
            assertThatThrownBy(() -> new NotificationPoussee(id, ICI, "a", sujet, Canal.MOBILE,
                    "c".repeat(NotificationPoussee.CLE_MAXIMALE + 1), MAINTENANT)).hasMessageContaining("clé");
            assertThat(new NotificationPoussee(id, ICI, "a", sujet, Canal.MOBILE,
                    "c".repeat(NotificationPoussee.CLE_MAXIMALE), MAINTENANT).cleDIdempotence()).hasSize(200);
        }
    }

    @Nested
    @DisplayName("Reprise à délai croissant")
    class Reprise {

        @Test
        @DisplayName("le délai double à chaque échec, jusqu'au plafond")
        void delais() {
            assertThat(REPRISE.delaiApres(0)).isEqualTo(Duration.ofSeconds(30));
            assertThat(REPRISE.delaiApres(1)).isEqualTo(Duration.ofSeconds(30));
            assertThat(REPRISE.delaiApres(2)).isEqualTo(Duration.ofMinutes(1));
            assertThat(REPRISE.delaiApres(3)).isEqualTo(Duration.ofMinutes(2));
            assertThat(REPRISE.delaiApres(4)).isEqualTo(Duration.ofMinutes(2));
            assertThat(REPRISE.delaiApres(Integer.MAX_VALUE)).as("sans débordement").isEqualTo(Duration.ofMinutes(2));
            assertThat(PolitiqueDeReprise.PAR_DEFAUT.delaiApres(50)).isEqualTo(Duration.ofHours(1));
        }

        @Test
        @DisplayName("les tentatives s'épuisent au maximum")
        void epuisement() {
            assertThat(REPRISE.estEpuisee(3)).isFalse();
            assertThat(REPRISE.estEpuisee(4)).isTrue();
        }

        @Test
        @DisplayName("une politique incohérente est refusée")
        void invariants() {
            Duration seconde = Duration.ofSeconds(1);
            assertThatThrownBy(() -> new PolitiqueDeReprise(null, seconde, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PolitiqueDeReprise(seconde, null, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PolitiqueDeReprise(Duration.ZERO, seconde, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PolitiqueDeReprise(seconde.negated(), seconde, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PolitiqueDeReprise(Duration.ofSeconds(2), seconde, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PolitiqueDeReprise(seconde, seconde, 0))
                    .hasMessageContaining("au moins une fois");
        }
    }

    @Nested
    @DisplayName("Envoi dans la boîte d'envoi")
    class Envoi {

        @Test
        @DisplayName("un envoi déposé est dû aussitôt, et seulement en attente")
        void depot() {
            EnvoiDeNotification envoi = EnvoiDeNotification.deposer(notification(Canal.APPLICATION));

            assertThat(envoi.etat()).isEqualTo(EnvoiDeNotification.Etat.EN_ATTENTE);
            assertThat(envoi.tentatives()).isZero();
            assertThat(envoi.estDu(MAINTENANT)).isTrue();
            assertThat(envoi.estDu(MAINTENANT.minusSeconds(1))).isFalse();
        }

        @Test
        @DisplayName("livré : l'envoi est clos et la tentative journalisée")
        void livre() {
            EnvoiDeNotification.Consignation consignation = EnvoiDeNotification.deposer(notification(Canal.MOBILE))
                    .consigner(new ResultatDeLivraison.Livree("1 accepté"), MAINTENANT, REPRISE);

            assertThat(consignation.envoi().etat()).isEqualTo(EnvoiDeNotification.Etat.LIVREE);
            assertThat(consignation.envoi().estDu(MAINTENANT.plusSeconds(3600))).isFalse();
            assertThat(consignation.tentative()).isEqualTo(new TentativeDeLivraison(
                    consignation.envoi().notification().identifiant(), 1, MAINTENANT,
                    TentativeDeLivraison.Issue.LIVREE, "1 accepté"));
            assertThatThrownBy(() -> consignation.envoi().consigner(new ResultatDeLivraison.Livree("encore"),
                    MAINTENANT, REPRISE)).hasMessageContaining("ne se tente plus");
        }

        @Test
        @DisplayName("échec temporaire : repris après un délai qui double, abandonné à la dernière tentative")
        void repriseCroissante() {
            EnvoiDeNotification envoi = EnvoiDeNotification.deposer(notification(Canal.MOBILE));
            ResultatDeLivraison sature = new ResultatDeLivraison.EchecTemporaire("statut 429");
            Instant instant = MAINTENANT;
            for (Duration attendu : new Duration[] {Duration.ofSeconds(30), Duration.ofMinutes(1),
                    Duration.ofMinutes(2)}) {
                EnvoiDeNotification.Consignation consignation = envoi.consigner(sature, instant, REPRISE);
                envoi = consignation.envoi();
                assertThat(consignation.tentative().issue()).isEqualTo(TentativeDeLivraison.Issue.ECHEC_TEMPORAIRE);
                assertThat(envoi.etat()).isEqualTo(EnvoiDeNotification.Etat.EN_ATTENTE);
                assertThat(envoi.prochaineTentative()).isEqualTo(instant.plus(attendu));
                assertThat(envoi.estDu(instant)).isFalse();
                instant = envoi.prochaineTentative();
            }

            EnvoiDeNotification.Consignation derniere = envoi.consigner(sature, instant, REPRISE);
            assertThat(derniere.envoi().etat()).isEqualTo(EnvoiDeNotification.Etat.ABANDONNEE);
            assertThat(derniere.envoi().tentatives()).isEqualTo(4);
        }

        @Test
        @DisplayName("échec définitif : abandonné dès la première tentative")
        void echecDefinitif() {
            EnvoiDeNotification.Consignation consignation = EnvoiDeNotification.deposer(notification(Canal.MOBILE))
                    .consigner(new ResultatDeLivraison.EchecDefinitif("DeviceNotRegistered"), MAINTENANT, REPRISE);

            assertThat(consignation.envoi().etat()).isEqualTo(EnvoiDeNotification.Etat.ABANDONNEE);
            assertThat(consignation.tentative().issue()).isEqualTo(TentativeDeLivraison.Issue.ECHEC_DEFINITIF);
            assertThat(consignation.tentative().detail()).isEqualTo("DeviceNotRegistered");
        }

        @Test
        @DisplayName("un envoi porte sa notification, son état, sa prochaine tentative et un compte positif")
        void invariants() {
            NotificationPoussee notification = notification(Canal.MOBILE);
            EnvoiDeNotification.Etat attente = EnvoiDeNotification.Etat.EN_ATTENTE;
            assertThatThrownBy(() -> new EnvoiDeNotification(null, attente, 0, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnvoiDeNotification(notification, null, 0, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnvoiDeNotification(notification, attente, 0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnvoiDeNotification(notification, attente, -1, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Jeton d'appareil")
    class Jeton {

        @Test
        @DisplayName("les deux formats de jeton Expo sont admis")
        void formatsAdmis() {
            assertThat(new JetonDAppareil(ICI, "inf.a", "ExponentPushToken[xxxxAAAA-_1]",
                    JetonDAppareil.Plateforme.IOS, MAINTENANT).jeton()).startsWith("Exponent");
            assertThat(new JetonDAppareil(ICI, "inf.a", "ExpoPushToken[abc]", JetonDAppareil.Plateforme.ANDROID,
                    MAINTENANT).plateforme()).isEqualTo(JetonDAppareil.Plateforme.ANDROID);
        }

        @Test
        @DisplayName("un jeton hors format, sans personne, sans plateforme ou sans date est refusé")
        void refus() {
            JetonDAppareil.Plateforme ios = JetonDAppareil.Plateforme.IOS;
            String jeton = "ExpoPushToken[abc]";
            for (String horsFormat : new String[] {null, "", "abc", "ExpoPushToken[]", "ExpoPushToken[a b]",
                    "ExpoPushToken[" + "a".repeat(201) + "]", "ExpoPushToken[abc]<script>"}) {
                assertThatThrownBy(() -> new JetonDAppareil(ICI, "inf.a", horsFormat, ios, MAINTENANT))
                        .as(String.valueOf(horsFormat)).hasMessageContaining("format");
            }
            assertThatThrownBy(() -> new JetonDAppareil(ICI, null, jeton, ios, MAINTENANT))
                    .hasMessageContaining("personne");
            assertThatThrownBy(() -> new JetonDAppareil(ICI, " ", jeton, ios, MAINTENANT))
                    .hasMessageContaining("personne");
            assertThatThrownBy(() -> new JetonDAppareil(null, "inf.a", jeton, ios, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JetonDAppareil(ICI, "inf.a", jeton, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JetonDAppareil(ICI, "inf.a", jeton, ios, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("chaque canal a sa clé de paramètre")
    void canaux() {
        assertThat(Arrays.stream(Canal.values()).map(Canal::cle)).containsExactly("Application", "Mobile");
    }
}
