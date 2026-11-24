package ca.vinaitsolution.telesoin.application.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.TentativeDeLivraison;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Émettre, livrer et lire les notifications poussées (critères 6.5 et 6.7, ADR-0095), sur doubles. */
@DisplayName("Notifications poussées : émission, relais, lecture (critères 6.5 et 6.7, ADR-0095)")
class NotificationsApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement AILLEURS = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2026-11-24T14:00:00Z");
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");

    private final NotificationsEnMemoire.Boite boite = new NotificationsEnMemoire.Boite();
    private final AtomicLong compteur = new AtomicLong();

    private EmettreDesNotifications emettre(ParametresDEssai parametres) {
        return new EmettreDesNotifications(boite, new PreferencesDeDiffusionDeLEtablissement(parametres.lecture()),
                () -> new UUID(0xA1, compteur.incrementAndGet()));
    }

    private static ContexteAutorisation contexte(String qui, Role role) {
        return new ContexteAutorisation(qui, ICI, Set.of(), EnumSet.of(role));
    }

    @Nested
    @DisplayName("Émettre")
    class Emettre {

        @Test
        @DisplayName("une notification par destinataire distinct et par canal retenu; la même origine ne part qu'une fois")
        void parDestinataireEtCanal() {
            EmettreDesNotifications emettre = emettre(new ParametresDEssai());

            int deposes = emettre.emettre(ICI, SujetDeNotification.TOURNEE_MODIFIEE, List.of("inf.b", "inf.a", "inf.b"),
                    "avis:1", MAINTENANT);

            assertThat(deposes).isEqualTo(4);
            assertThat(boite.tous()).extracting(envoi -> envoi.notification().destinataire(),
                    envoi -> envoi.notification().canal(), envoi -> envoi.notification().cleDIdempotence())
                    .containsExactly(tuple("inf.a", Canal.APPLICATION, "TOURNEE_MODIFIEE:avis:1:inf.a"),
                            tuple("inf.a", Canal.MOBILE, "TOURNEE_MODIFIEE:avis:1:inf.a"),
                            tuple("inf.b", Canal.APPLICATION, "TOURNEE_MODIFIEE:avis:1:inf.b"),
                            tuple("inf.b", Canal.MOBILE, "TOURNEE_MODIFIEE:avis:1:inf.b"));
            assertThat(boite.tous()).allMatch(envoi -> envoi.estDu(MAINTENANT));

            assertThat(emettre.emettre(ICI, SujetDeNotification.TOURNEE_MODIFIEE, List.of("inf.a"), "avis:1",
                    MAINTENANT.plusSeconds(5))).as("idempotence").isZero();
            assertThat(boite.tous()).hasSize(4);
        }

        @Test
        @DisplayName("le canal est un paramètre de l'établissement : sans mobile ici, seul le canal applicatif part")
        void canalParConfiguration() {
            EmettreDesNotifications emettre = emettre(new ParametresDEssai().avec(ICI, "plateforme",
                    SujetDeNotification.TOURNEE_MODIFIEE.parametre(Canal.MOBILE), "false"));

            emettre.emettre(ICI, SujetDeNotification.TOURNEE_MODIFIEE, List.of("inf.a"), "avis:1", MAINTENANT);
            emettre.emettre(AILLEURS, SujetDeNotification.TOURNEE_MODIFIEE, List.of("inf.z"), "avis:2", MAINTENANT);

            assertThat(boite.tous()).extracting(envoi -> envoi.notification().etablissement(),
                    envoi -> envoi.notification().canal())
                    .containsExactly(tuple(ICI, Canal.APPLICATION), tuple(AILLEURS, Canal.APPLICATION),
                            tuple(AILLEURS, Canal.MOBILE));
        }

        @Test
        @DisplayName("sans destinataire, rien n'est déposé")
        void sansDestinataire() {
            assertThat(emettre(new ParametresDEssai()).emettre(ICI, SujetDeNotification.INTERVENTION_A_PLANIFIER,
                    List.of(), "plan:1", MAINTENANT)).isZero();
            assertThat(boite.tous()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Livrer")
    class Livrer {

        private final List<NotificationPoussee> remises = new ArrayList<>();
        private Instant maintenant = MAINTENANT;

        private CanalDeNotification canal(Canal lequel, ResultatDeLivraison resultat) {
            return new CanalDeNotification() {
                @Override
                public Canal canal() {
                    return lequel;
                }

                @Override
                public ResultatDeLivraison livrer(NotificationPoussee notification) {
                    remises.add(notification);
                    return resultat;
                }
            };
        }

        private LivrerLesNotifications relais(List<CanalDeNotification> canaux) {
            return new LivrerLesNotifications(boite, canaux, new PolitiqueDeReprise(Duration.ofSeconds(30),
                    Duration.ofMinutes(5), 3), new Clock() {
                        @Override
                        public ZoneId getZone() {
                            return TORONTO;
                        }

                        @Override
                        public Clock withZone(ZoneId zone) {
                            return this;
                        }

                        @Override
                        public Instant instant() {
                            return maintenant;
                        }
                    });
        }

        private void deposer(int combien) {
            emettre(new ParametresDEssai()).emettre(ICI, SujetDeNotification.TOURNEE_MODIFIEE,
                    java.util.stream.IntStream.rangeClosed(1, combien).mapToObj(rang -> "inf." + rang).toList(),
                    "avis:1", MAINTENANT);
        }

        @Test
        @DisplayName("chaque envoi dû part par son canal; l'issue est consignée au journal des livraisons")
        void livre() {
            deposer(1);
            LivrerLesNotifications relais = relais(List.of(canal(Canal.APPLICATION, new ResultatDeLivraison.Livree(
                    "remise")), canal(Canal.MOBILE, new ResultatDeLivraison.EchecTemporaire("statut 503"))));

            assertThat(relais.livrerCeQuiEstDu(10)).isEqualTo(1);

            assertThat(boite.tous()).extracting(envoi -> envoi.notification().canal(), EnvoiDeNotification::etat)
                    .containsExactly(tuple(Canal.APPLICATION, EnvoiDeNotification.Etat.LIVREE),
                            tuple(Canal.MOBILE, EnvoiDeNotification.Etat.EN_ATTENTE));
            assertThat(boite.journal).extracting(TentativeDeLivraison::issue).containsExactly(
                    TentativeDeLivraison.Issue.LIVREE, TentativeDeLivraison.Issue.ECHEC_TEMPORAIRE);
            assertThat(relais.livrerCeQuiEstDu(10)).as("rien n'est dû avant le délai de reprise").isZero();
            assertThat(remises).hasSize(2);

            maintenant = MAINTENANT.plusSeconds(30);
            relais.livrerCeQuiEstDu(10);
            assertThat(remises).hasSize(3);
        }

        @Test
        @DisplayName("un canal absent de l'environnement abandonne l'envoi en le disant; une panne se reprend")
        void canalAbsentEtPanne() {
            deposer(1);
            CanalDeNotification enPanne = new CanalDeNotification() {
                @Override
                public Canal canal() {
                    return Canal.APPLICATION;
                }

                @Override
                public ResultatDeLivraison livrer(NotificationPoussee notification) {
                    throw new IllegalStateException("courtier tombé");
                }
            };

            assertThat(relais(List.of(enPanne)).livrerCeQuiEstDu(10)).isZero();

            assertThat(boite.tous()).extracting(envoi -> envoi.notification().canal(), EnvoiDeNotification::etat)
                    .containsExactly(tuple(Canal.APPLICATION, EnvoiDeNotification.Etat.EN_ATTENTE),
                            tuple(Canal.MOBILE, EnvoiDeNotification.Etat.ABANDONNEE));
            assertThat(boite.journal).extracting(TentativeDeLivraison::detail).containsExactly(
                    "Canal en panne : IllegalStateException", "Canal MOBILE non offert dans cet environnement.");
        }

        @Test
        @DisplayName("un passage ne livre pas plus que sa limite")
        void limite() {
            deposer(3);
            LivrerLesNotifications relais = relais(List.of(canal(Canal.APPLICATION,
                    new ResultatDeLivraison.Livree("remise")), canal(Canal.MOBILE,
                    new ResultatDeLivraison.Livree("accepté"))));

            assertThat(relais.livrerCeQuiEstDu(4)).isEqualTo(4);
            assertThat(relais.livrerCeQuiEstDu(4)).isEqualTo(2);
            assertThat(relais.livrerCeQuiEstDu(4)).isZero();
        }
    }

    @Nested
    @DisplayName("Lire et enregistrer son appareil")
    class Lire {

        private final ParametresDEssai parametres = new ParametresDEssai(Clock.fixed(MAINTENANT, TORONTO));

        @Test
        @DisplayName("chacun lit les siennes, livrées dans l'application depuis sept jours, en heure locale")
        void mesNotifications() {
            NotificationPoussee recente = new NotificationPoussee(UUID.randomUUID(), ICI, "inf.a",
                    SujetDeNotification.INTERVENTION_A_PLANIFIER, Canal.APPLICATION, "a", MAINTENANT.minusSeconds(60));
            NotificationPoussee ancienne = new NotificationPoussee(UUID.randomUUID(), ICI, "inf.a",
                    SujetDeNotification.TOURNEE_MODIFIEE, Canal.APPLICATION, "b", MAINTENANT.minus(Duration.ofDays(8)));
            NotificationPoussee mobile = new NotificationPoussee(UUID.randomUUID(), ICI, "inf.a",
                    SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE, "c", MAINTENANT);
            NotificationPoussee autre = new NotificationPoussee(UUID.randomUUID(), ICI, "inf.b",
                    SujetDeNotification.TOURNEE_MODIFIEE, Canal.APPLICATION, "d", MAINTENANT);
            NotificationPoussee enAttente = new NotificationPoussee(UUID.randomUUID(), ICI, "inf.a",
                    SujetDeNotification.TOURNEE_MODIFIEE, Canal.APPLICATION, "e", MAINTENANT);
            for (NotificationPoussee livree : List.of(recente, ancienne, mobile, autre)) {
                boite.deposer(List.of(EnvoiDeNotification.deposer(livree)));
                boite.consigner(EnvoiDeNotification.deposer(livree).consigner(new ResultatDeLivraison.Livree("ok"),
                        MAINTENANT, PolitiqueDeReprise.PAR_DEFAUT));
            }
            boite.deposer(List.of(EnvoiDeNotification.deposer(enAttente)));

            List<ConsulterMesNotifications.VueNotification> vues = new ConsulterMesNotifications(boite,
                    parametres.lecture()).mesNotifications(contexte("inf.a", Role.ROLE_TS_PILOTAGE));

            assertThat(vues).singleElement().isEqualTo(new ConsulterMesNotifications.VueNotification(
                    recente.identifiant().toString(), "INTERVENTION_A_PLANIFIER", "Une intervention reste à planifier",
                    "Ouvrez l'écran des routes pour voir les anomalies.", "/routes", "2026-11-24T08:59"));
        }

        @Test
        @DisplayName("un usager ou un proche ne lit ni n'enregistre rien")
        void reserveAuPersonnel() {
            ConsulterMesNotifications consulter = new ConsulterMesNotifications(boite, parametres.lecture());
            EnregistrerMonAppareil enregistrer = new EnregistrerMonAppareil(new NotificationsEnMemoire.Jetons(),
                    parametres.lecture());
            for (Role role : List.of(Role.ROLE_TS_USAGER, Role.ROLE_TS_PROCHE)) {
                assertThatThrownBy(() -> consulter.mesNotifications(contexte("louise", role)))
                        .isInstanceOf(AccesRefuse.class);
                assertThatThrownBy(() -> enregistrer.enregistrer(contexte("louise", role), "ExpoPushToken[a]", "IOS"))
                        .isInstanceOf(AccesRefuse.class);
            }
        }

        @Test
        @DisplayName("l'appareil s'enregistre au nom de la session; une plateforme inconnue est refusée")
        void enregistrerMonAppareil() {
            NotificationsEnMemoire.Jetons jetons = new NotificationsEnMemoire.Jetons();
            EnregistrerMonAppareil enregistrer = new EnregistrerMonAppareil(jetons, parametres.lecture());

            enregistrer.enregistrer(contexte("inf.a", Role.ROLE_TS_INTERVENANT), "ExponentPushToken[abc]", "ANDROID");

            assertThat(jetons.deLUtilisateur(ICI, "inf.a")).singleElement().isEqualTo(new JetonDAppareil(ICI, "inf.a",
                    "ExponentPushToken[abc]", JetonDAppareil.Plateforme.ANDROID, MAINTENANT));
            assertThatThrownBy(() -> enregistrer.enregistrer(contexte("inf.a", Role.ROLE_TS_INTERVENANT),
                    "ExponentPushToken[abc]", "WINDOWS")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("IOS ou ANDROID");
            assertThatThrownBy(() -> enregistrer.enregistrer(contexte("inf.a", Role.ROLE_TS_INTERVENANT),
                    "ExponentPushToken[abc]", null)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
