package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications;
import ca.vinaitsolution.telesoin.application.planification.EcritureNotifiee;
import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.notification.RecuARelire;
import ca.vinaitsolution.telesoin.domain.notification.RecusDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.ReleveDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.TentativeDeLivraison;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/** Doubles en mémoire de la boîte d'envoi et des appareils enregistrés (ADR-0095). */
public final class NotificationsEnMemoire {

    private NotificationsEnMemoire() {
    }

    /** Une écriture de la planification qui dépose ses notifications dans cette boîte, tous canaux ouverts. */
    public static EcritureNotifiee ecriture(Boite boite) {
        AtomicLong compteur = new AtomicLong();
        return new EcritureNotifiee(new ContinuiteEnMemoire.Transaction(), new EmettreDesNotifications(boite,
                (etablissement, sujet, canal) -> sujet.diffuseParDefaut(canal),
                () -> new UUID(0xB0, compteur.incrementAndGet())));
    }

    /** La boîte d'envoi : idempotente par (établissement, clé, canal), comme la base. */
    public static final class Boite implements BoiteDEnvoi, NotificationsRecues, RecusDeLivraison {

        private final Map<UUID, EnvoiDeNotification> envois = new LinkedHashMap<>();
        public final List<TentativeDeLivraison> journal = new ArrayList<>();
        /** ADR-0109 : les reçus de la passerelle, à relire puis relus, et leurs relectures au journal. */
        private final List<RecuARelire> recus = new ArrayList<>();
        public final List<ReleveDuRecu> releves = new ArrayList<>();

        public List<EnvoiDeNotification> tous() {
            return List.copyOf(envois.values());
        }

        @Override
        public int deposer(List<EnvoiDeNotification> nouveaux) {
            int ajoutes = 0;
            for (EnvoiDeNotification envoi : nouveaux) {
                NotificationPoussee notification = envoi.notification();
                boolean connu = envois.values().stream().map(EnvoiDeNotification::notification).anyMatch(deja ->
                        deja.etablissement().equals(notification.etablissement())
                                && deja.cleDIdempotence().equals(notification.cleDIdempotence())
                                && deja.canal() == notification.canal());
                if (!connu) {
                    envois.put(notification.identifiant(), envoi);
                    ajoutes++;
                }
            }
            return ajoutes;
        }

        @Override
        public List<EnvoiDeNotification> dus(Instant maintenant, int limite) {
            return envois.values().stream().filter(envoi -> envoi.estDu(maintenant))
                    .sorted(Comparator.comparing(EnvoiDeNotification::prochaineTentative)
                            .thenComparing(envoi -> envoi.notification().creeeLe()))
                    .limit(limite).toList();
        }

        @Override
        public void consigner(EnvoiDeNotification.Consignation consignation) {
            envois.put(consignation.envoi().notification().identifiant(), consignation.envoi());
            journal.add(consignation.tentative());
            recus.addAll(consignation.recus());
        }

        @Override
        public List<RecuARelire> aRelire(Instant acceptesAuPlusTard, int limite) {
            return recus.stream().filter(recu -> !recu.accepteLe().isAfter(acceptesAuPlusTard))
                    .sorted(Comparator.comparing(RecuARelire::accepteLe)).limit(limite).toList();
        }

        @Override
        public void consigner(ReleveDuRecu releve) {
            recus.removeIf(recu -> recu.etablissement().equals(releve.recu().etablissement())
                    && recu.ticket().equals(releve.recu().ticket()));
            releves.add(releve);
        }

        @Override
        public List<NotificationPoussee> livrees(ContexteAutorisation contexte, String destinataire, Canal canal,
                                                 Instant depuis) {
            return envois.values().stream().filter(envoi -> envoi.etat() == EnvoiDeNotification.Etat.LIVREE)
                    .map(EnvoiDeNotification::notification)
                    .filter(notification -> notification.etablissement().equals(contexte.etablissement())
                            && notification.destinataire().equals(destinataire) && notification.canal() == canal
                            && !notification.creeeLe().isBefore(depuis))
                    .sorted(Comparator.comparing(NotificationPoussee::creeeLe).reversed()).toList();
        }
    }

    /** Les appareils enregistrés, un jeton par établissement. */
    public static final class Jetons implements DepotJetonsDAppareil {

        private final Map<String, JetonDAppareil> jetons = new LinkedHashMap<>();

        private static String cle(IdentifiantEtablissement etablissement, String jeton) {
            return etablissement.code() + "|" + jeton;
        }

        @Override
        public void enregistrer(JetonDAppareil jeton) {
            jetons.put(cle(jeton.etablissement(), jeton.jeton()), jeton);
        }

        @Override
        public List<JetonDAppareil> deLUtilisateur(IdentifiantEtablissement etablissement, String utilisateur) {
            return jetons.values().stream().filter(jeton -> jeton.etablissement().equals(etablissement)
                    && jeton.utilisateur().equals(utilisateur)).toList();
        }

        @Override
        public void retirer(IdentifiantEtablissement etablissement, String jeton) {
            jetons.remove(cle(etablissement, jeton));
        }
    }
}
