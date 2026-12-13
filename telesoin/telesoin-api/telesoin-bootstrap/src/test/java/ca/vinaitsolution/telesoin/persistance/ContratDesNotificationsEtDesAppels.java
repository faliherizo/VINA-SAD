package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.InterfacesEtEchangesDuContratJpa.contexte;
import static ca.vinaitsolution.telesoin.persistance.InterfacesEtEchangesDuContratJpa.issuesEnsemble;
import static ca.vinaitsolution.telesoin.persistance.InterfacesEtEchangesDuContratJpa.namValide;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.EtatDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.RecuARelire;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.notification.RecusDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.ReleveDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelTenu;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelsTenus;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDAppel;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDAppel;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports des notifications poussées et des appels tenus, portés en JPA au lot h-9 (US-609-h9, ADR-0229) —
 * boîte d'envoi et journal des livraisons, reçus à relire, appareils enregistrés, appels tenus et leurs liens aux
 * occurrences —, joué sur chaque SGBD : chaque écrit se relit à l'identique et dans son ordre; un dépôt, une inscription
 * ou un lien ne s'inscrit qu'une fois, même entre écritures simultanées, sans erreur; deux consignations simultanées de
 * la même tentative ne laissent qu'une ligne au journal; les relectures des reçus d'un même envoi se rangent à la suite
 * sans se disputer leur numéro; rien ne franchit l'établissement.
 */
public interface ContratDesNotificationsEtDesAppels extends InterfacesEtEchangesDuContratJpa {

    BoiteDEnvoi boiteDEnvoi();

    NotificationsRecues notificationsRecues();

    RecusDeLivraison recusDeLivraison();

    DepotJetonsDAppareil depotDesJetons();

    AppelsTenus appelsTenus();

    DepotLiensDAppel depotDesLiensDAppel();

    private static NotificationPoussee notification(IdentifiantEtablissement ici, String qui, String cle, Canal canal,
                                                    Instant le) {
        return new NotificationPoussee(UUID.randomUUID(), ici, qui, SujetDeNotification.TOURNEE_MODIFIEE, canal, cle,
                le);
    }

    private static String unique() {
        return UUID.randomUUID().toString();
    }

    private int deposer(IdentifiantEtablissement ici, EnvoiDeNotification... envois) {
        return sous(ici, () -> boiteDEnvoi().deposer(List.of(envois)));
    }

    private void consigner(EnvoiDeNotification.Consignation consignation) {
        ordonnanceur(() -> {
            boiteDEnvoi().consigner(consignation);
            return null;
        });
    }

    private List<UUID> dusParmi(Instant maintenant, int limite, Set<UUID> parmi) {
        return ordonnanceur(() -> boiteDEnvoi().dus(maintenant, limite)).stream()
                .map(envoi -> envoi.notification().identifiant()).filter(parmi::contains).toList();
    }

    private List<Integer> journal(UUID envoi) {
        return jdbcDeLApplication().queryForList("select numero from livraison_de_notification where envoi_id = ? "
                + "order by numero", Integer.class, dialecte().versBase(envoi));
    }

    @Test
    @DisplayName("boîte d'envoi : dépôt idempotent par (établissement, clé, canal); dus échus dans l'ordre; consignés "
            + "et livrés relus à l'identique, dans leur établissement")
    default void laBoiteDEnvoi() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        String cle = unique();
        String qui = unique();
        Instant t0 = LE.plus(Duration.ofDays(3_650));
        NotificationPoussee premiere = notification(ici, qui, cle, Canal.APPLICATION, t0);
        NotificationPoussee seconde = notification(ici, qui, unique(), Canal.APPLICATION, t0.plusSeconds(1));
        NotificationPoussee future = notification(ici, qui, unique(), Canal.MOBILE, t0.plusSeconds(60));

        assertThat(deposer(ici, EnvoiDeNotification.deposer(seconde), EnvoiDeNotification.deposer(premiere),
                EnvoiDeNotification.deposer(future))).isEqualTo(3);
        assertThat(deposer(ici, EnvoiDeNotification.deposer(notification(ici, qui, cle, Canal.APPLICATION, t0))))
                .as("même clé, même canal : ignoré").isZero();
        assertThat(deposer(ici, EnvoiDeNotification.deposer(notification(ici, qui, cle, Canal.MOBILE, t0))))
                .as("autre canal").isOne();
        assertThat(deposer(ailleurs, EnvoiDeNotification.deposer(notification(ailleurs, qui, cle, Canal.APPLICATION,
                t0)))).as("autre établissement").isOne();

        Set<UUID> miens = Set.of(premiere.identifiant(), seconde.identifiant(), future.identifiant());
        assertThat(dusParmi(t0.plusSeconds(5), 10_000, miens)).containsExactly(premiere.identifiant(),
                seconde.identifiant());
        assertThat(ordonnanceur(() -> boiteDEnvoi().dus(t0.plusSeconds(5), 1))).hasSize(1);
        assertThat(ordonnanceur(() -> boiteDEnvoi().dus(t0.plusSeconds(5), 10_000)))
                .contains(EnvoiDeNotification.deposer(premiere), EnvoiDeNotification.deposer(seconde));

        EnvoiDeNotification.Consignation reprise = EnvoiDeNotification.deposer(seconde).consigner(
                new ResultatDeLivraison.EchecTemporaire("statut 503"), t0.plusSeconds(5), PolitiqueDeReprise.PAR_DEFAUT);
        consigner(reprise);
        consigner(EnvoiDeNotification.deposer(premiere).consigner(new ResultatDeLivraison.Livree("x".repeat(600)),
                t0.plusSeconds(5), PolitiqueDeReprise.PAR_DEFAUT));

        assertThat(dusParmi(t0.plusSeconds(6), 10_000, miens)).isEmpty();
        assertThat(ordonnanceur(() -> boiteDEnvoi().dus(reprise.envoi().prochaineTentative(), 10_000)))
                .contains(reprise.envoi());
        assertThat(jdbcDeLApplication().queryForObject("select detail from livraison_de_notification where envoi_id = ?",
                String.class, dialecte().versBase(premiere.identifiant()))).as("tronqué à 500").hasSize(500);
        assertThat(notificationsRecues().livrees(contexte(ici), qui, Canal.APPLICATION, t0)).containsExactly(premiere);
        assertThat(notificationsRecues().livrees(contexte(ici), qui, Canal.APPLICATION, t0.plusSeconds(1))).isEmpty();
        assertThat(notificationsRecues().livrees(contexte(ici), qui, Canal.MOBILE, t0)).isEmpty();
        assertThat(sous(ailleurs, () -> notificationsRecues().livrees(contexte(ailleurs), qui, Canal.APPLICATION, t0)))
                .isEmpty();
    }

    @Test
    @DisplayName("boîte d'envoi : dépôts simultanés de la même clé : un seul l'emporte, sans erreur")
    default void depotsSimultanes() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        String cle = unique();

        List<Object> issues = issuesEnsemble(() -> deposer(ici, EnvoiDeNotification.deposer(notification(ici, "inf.a",
                cle, Canal.MOBILE, LE))));

        assertThat(issues).as("aucune erreur, un seul dépôt").containsOnly(0, 1).containsOnlyOnce(1);
        assertThat(jdbcDeLApplication().queryForObject("select count(*) from envoi_de_notification "
                + "where etablissement = ? and cle_d_idempotence = ?", Integer.class, ici.code(), cle)).isOne();
    }

    @Test
    @DisplayName("boîte d'envoi : consignations simultanées de la même tentative : une ligne au journal, les autres "
            + "refusées entières")
    default void consignationsSimultanees() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        EnvoiDeNotification envoi = EnvoiDeNotification.deposer(notification(ici, "inf.a", unique(), Canal.MOBILE, LE));
        deposer(ici, envoi);
        EnvoiDeNotification.Consignation consignation = envoi.consigner(new ResultatDeLivraison.Livree("accepté",
                List.of(new RecuAttendu(unique(), "ExponentPushToken[a]"))), LE, PolitiqueDeReprise.PAR_DEFAUT);

        List<Object> issues = issuesEnsemble(() -> {
            consigner(consignation);
            return "consignée";
        });

        assertThat(issues).containsOnlyOnce("consignée");
        assertThat(issues).filteredOn(issue -> !"consignée".equals(issue))
                .allSatisfy(issue -> assertThat(issue).isInstanceOf(DataIntegrityViolationException.class));
        assertThat(journal(envoi.notification().identifiant())).containsExactly(1);
        assertThat(jdbcDeLApplication().queryForObject("select count(*) from recu_a_relire where envoi_id = ?",
                Integer.class, dialecte().versBase(envoi.notification().identifiant()))).isOne();
    }

    @Test
    @DisplayName("reçus : à relire dans l'ordre; relectures simultanées des reçus d'un envoi rangées à la suite; un "
            + "reçu relu ne s'ajoute plus au journal")
    default void lesRecusDeLivraison() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        Instant acceptation = LE.minus(Duration.ofDays(4_000)).plusSeconds(ici.code().hashCode() & 0xFFFF);
        EnvoiDeNotification envoi = EnvoiDeNotification.deposer(notification(ici, "inf.a", unique(), Canal.MOBILE,
                acceptation));
        deposer(ici, envoi);
        List<String> tickets = IntStream.range(0, PlanificationEtTerrainDuContratJpa.FILS).mapToObj(rang -> unique())
                .toList();
        consigner(envoi.consigner(new ResultatDeLivraison.Livree("accepté", tickets.stream()
                .map(ticket -> new RecuAttendu(ticket, "ExponentPushToken[" + ticket + "]")).toList()), acceptation,
                PolitiqueDeReprise.PAR_DEFAUT));

        List<RecuARelire> aRelire = ordonnanceur(() -> recusDeLivraison().aRelire(acceptation, 10_000)).stream()
                .filter(recu -> recu.etablissement().equals(ici)).toList();
        assertThat(aRelire).extracting(RecuARelire::ticket).containsExactlyInAnyOrderElementsOf(tickets);
        assertThat(aRelire).allSatisfy(recu -> {
            assertThat(recu.envoi()).isEqualTo(envoi.notification().identifiant());
            assertThat(recu.accepteLe()).isEqualTo(acceptation);
            assertThat(recu.jeton()).isEqualTo("ExponentPushToken[" + recu.ticket() + "]");
        });
        assertThat(ordonnanceur(() -> recusDeLivraison().aRelire(acceptation.minusSeconds(1), 10_000)))
                .noneMatch(recu -> recu.etablissement().equals(ici));
        assertThat(ordonnanceur(() -> recusDeLivraison().aRelire(acceptation, 1))).hasSize(1);

        List<ReleveDuRecu> releves = aRelire.stream().map(recu -> recu.relever(Optional.of(new EtatDuRecu.Remis()),
                acceptation.plusSeconds(900)).orElseThrow()).toList();
        java.util.concurrent.atomic.AtomicInteger suivant = new java.util.concurrent.atomic.AtomicInteger();
        List<Object> issues = issuesEnsemble(() -> {
            ReleveDuRecu releve = releves.get(suivant.getAndIncrement());
            ordonnanceur(() -> {
                recusDeLivraison().consigner(releve);
                return null;
            });
            return "relu";
        });

        assertThat(issues).containsOnly("relu");
        assertThat(journal(envoi.notification().identifiant())).containsExactly(1, 2, 3, 4, 5);
        assertThat(ordonnanceur(() -> recusDeLivraison().aRelire(acceptation, 10_000)))
                .noneMatch(recu -> recu.etablissement().equals(ici));

        assertThat(issuesEnsemble(() -> {
            ordonnanceur(() -> {
                recusDeLivraison().consigner(releves.getFirst());
                return null;
            });
            return "relu";
        })).containsOnly("relu");
        assertThat(journal(envoi.notification().identifiant())).as("un reçu relu ne se relit plus").hasSize(5);
    }

    @Test
    @DisplayName("appareils : le dernier enregistrement fait foi, même simultané; relus par compte; retirés")
    default void appareils() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotJetonsDAppareil jetons = sousLaPortee(DepotJetonsDAppareil.class, depotDesJetons());
        JetonDAppareil ancien = new JetonDAppareil(ici, "inf.a", "ExponentPushToken[1]", JetonDAppareil.Plateforme.IOS,
                LE);
        JetonDAppareil second = new JetonDAppareil(ici, "inf.a", "ExponentPushToken[2]",
                JetonDAppareil.Plateforme.ANDROID, LE.plusSeconds(10));
        jetons.enregistrer(second);
        jetons.enregistrer(ancien);
        jetons.enregistrer(new JetonDAppareil(ailleurs, "inf.a", "ExponentPushToken[1]",
                JetonDAppareil.Plateforme.IOS, LE));

        assertThat(jetons.deLUtilisateur(ici, "inf.a")).containsExactly(ancien, second);

        JetonDAppareil repris = new JetonDAppareil(ici, "inf.b", "ExponentPushToken[1]",
                JetonDAppareil.Plateforme.ANDROID, LE.plusSeconds(20));
        jetons.enregistrer(repris);
        assertThat(jetons.deLUtilisateur(ici, "inf.a")).containsExactly(second);
        assertThat(jetons.deLUtilisateur(ici, "inf.b")).containsExactly(repris);

        JetonDAppareil simultane = new JetonDAppareil(ici, "inf.c", "ExponentPushToken[3]",
                JetonDAppareil.Plateforme.IOS, LE.plusSeconds(30));
        assertThat(issuesEnsemble(() -> {
            jetons.enregistrer(simultane);
            return "enregistré";
        })).containsOnly("enregistré");
        assertThat(jetons.deLUtilisateur(ici, "inf.c")).containsExactly(simultane);

        jetons.retirer(ici, "ExponentPushToken[1]");
        jetons.retirer(ici, "ExponentPushToken[inconnu]");
        assertThat(jetons.deLUtilisateur(ici, "inf.b")).isEmpty();
        assertThat(jetons.deLUtilisateur(ailleurs, "inf.a")).hasSize(1);
    }

    @Test
    @DisplayName("appels tenus : lus dans la période, dans l'ordre; liés une fois aux occurrences, même simultanément")
    default void appelsEtLiens() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager usager = usager(ici, "Roy", namValide());
        UUID tenu = sessionDAppel(ici, usager, LE.plusSeconds(60), LE.plusSeconds(70), LE.plusSeconds(600));
        UUID manque = sessionDAppel(ici, usager, LE, null, null);
        sessionDAppel(ici, usager, LE.plusSeconds(3_600), null, null);
        AppelsTenus appels = sousLaPortee(AppelsTenus.class, appelsTenus());
        DepotLiensDAppel liens = sousLaPortee(DepotLiensDAppel.class, depotDesLiensDAppel());

        assertThat(appels.deLUsager(contexte(ici), usager, new Intervalle(LE, LE.plusSeconds(3_600)))).containsExactly(
                new AppelTenu(manque, usager, LE, Optional.empty(), Optional.empty(), false),
                new AppelTenu(tenu, usager, LE.plusSeconds(60), Optional.of(LE.plusSeconds(70)),
                        Optional.of(LE.plusSeconds(600)), true));
        assertThat(appels.deLUsager(contexte(ailleurs), usager, new Intervalle(LE, LE.plusSeconds(3_600)))).isEmpty();

        UUID occurrence = UUID.randomUUID();
        LienDAppel premier = new LienDAppel(occurrence, tenu, ici, "inf.a", LE.plusSeconds(700));
        LienDAppel second = new LienDAppel(occurrence, manque, ici, "inf.b", LE.plusSeconds(800));
        liens.lier(premier);
        liens.lier(new LienDAppel(occurrence, tenu, ici, "intrus", LE.plusSeconds(900)));
        assertThat(issuesEnsemble(() -> {
            liens.lier(second);
            return "lié";
        })).containsOnly("lié");

        assertThat(liens.deLOccurrence(contexte(ici), occurrence)).as("le premier lien fait foi")
                .containsExactly(premier, second);
        assertThat(liens.deLOccurrence(contexte(ailleurs), occurrence)).isEmpty();
    }
}
