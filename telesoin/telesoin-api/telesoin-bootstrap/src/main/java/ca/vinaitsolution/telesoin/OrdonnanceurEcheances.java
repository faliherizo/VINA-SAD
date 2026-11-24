package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.communication.NotifierLesMesuresManquees;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.application.mesure.EchoirOccurrencesAttendues;
import ca.vinaitsolution.telesoin.application.securite.DetecterLesEvenementsDeSecurite;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Fait échoir les occurrences de mesure attendues dont la fenêtre s'est refermée sans donnée.
 *
 * <p>C'est ce traitement qui fait apparaître le statut « non prise ». Une mesure retransmise plus
 * tard, portant une heure de prise dans la fenêtre, fera ensuite basculer l'occurrence en « prise
 * mais non transmise » — la distinction demandée à la question 5 de l'avis.
 *
 * <p>Plusieurs instances de l'API peuvent tourner ensemble (Devis 17.5, ADR-0049) : chaque passage
 * est pris sous un verrou en base, tenu au moins jusqu'à peu avant le passage suivant. Une seule
 * instance l'exécute, et deux instances déphasées ne le doublent pas — un rappel n'est pas envoyé
 * deux fois parce que la plateforme a été mise à l'échelle.
 */
@Component
public class OrdonnanceurEcheances {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurEcheances.class);

    private final EchoirOccurrencesAttendues echoirOccurrencesAttendues;
    private final PasserUnAppel passerUnAppel;
    private final NotifierLesMesuresManquees notifierLesMesuresManquees;
    private final DetecterLesEvenementsDeSecurite detecterLesEvenementsDeSecurite;

    public OrdonnanceurEcheances(EchoirOccurrencesAttendues echoirOccurrencesAttendues,
                                 PasserUnAppel passerUnAppel,
                                 NotifierLesMesuresManquees notifierLesMesuresManquees,
                                 DetecterLesEvenementsDeSecurite detecterLesEvenementsDeSecurite) {
        this.echoirOccurrencesAttendues = echoirOccurrencesAttendues;
        this.passerUnAppel = passerUnAppel;
        this.notifierLesMesuresManquees = notifierLesMesuresManquees;
        this.detecterLesEvenementsDeSecurite = detecterLesEvenementsDeSecurite;
    }

    /**
     * FONC-S08 — relit les traces et propose les événements de sécurité à qualifier.
     *
     * <p>Cinq minutes, et non le quart d'heure des rappels : le verrou d'un compte dure quinze minutes et
     * s'efface à la connexion suivante; un passage plus espacé que lui laisserait filer des verrouillages.
     */
    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(fixedDelayString = "${telesoin.ordonnanceur.securite-ms:300000}")
    @SchedulerLock(name = "detecter-les-evenements-de-securite",
            lockAtLeastFor = "${telesoin.ordonnanceur.securite-verrou:PT4M}")
    public void detecterLesEvenementsDeSecurite() {
        int proposees = detecterLesEvenementsDeSecurite.executer();
        if (proposees > 0) {
            JOURNAL.warn("{} détection(s) de sécurité proposée(s) : à qualifier par l'exploitation.", proposees);
        }
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(fixedDelayString = "${telesoin.ordonnanceur.echeances-ms:300000}")
    @SchedulerLock(name = "faire-echoir-les-occurrences",
            lockAtLeastFor = "${telesoin.ordonnanceur.echeances-verrou:PT4M}")
    public void faireEchoirLesOccurrences() {
        int basculees = echoirOccurrencesAttendues.executer();
        if (basculees > 0) {
            JOURNAL.info("{} occurrence(s) de mesure attendue passée(s) à « non prise ».", basculees);
        }
    }

    /**
     * Clôt les appels qui ont sonné dans le vide.
     *
     * <p>Fermer un onglet ne prévient pas le serveur : un appel resté « ouvert » y demeure pour
     * toujours. L'écran de l'usager, qui propose de rejoindre les appels en cours, finissait par
     * lui offrir des salles vides ouvertes une heure plus tôt — et il y répondait, pendant que le
     * véritable appel sonnait ailleurs.
     *
     * <p>Marqués <strong>manqués</strong>, jamais terminés : c'est le signal qu'un télésuivi doit
     * conserver — un usager devenu injoignable.
     */
    /**
     * Prévient les personnes dont une mesure n'a pas été reçue.
     *
     * <p>Placé <strong>après</strong> le passage qui fait échoir les occurrences, et non avant :
     * c'est lui qui produit l'état « non prise » sur lequel cette notification s'appuie. Dans
     * l'autre ordre, le rappel partirait un tour plus tard — cinq minutes de retard sans raison.
     *
     * <p>Un quart d'heure entre deux passages, non cinq minutes. Le réglage de l'établissement
     * décide déjà de la fenêtre pendant laquelle un rappel est pertinent ; repasser plus souvent
     * n'avancerait rien et multiplierait les lectures de la table pour rien.
     */
    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(fixedDelayString = "${telesoin.ordonnanceur.notifications-ms:900000}")
    @SchedulerLock(name = "notifier-les-mesures-manquees",
            lockAtLeastFor = "${telesoin.ordonnanceur.notifications-verrou:PT14M}")
    public void notifierLesMesuresManquees() {
        int remises = notifierLesMesuresManquees.executer();
        if (remises > 0) {
            JOURNAL.info("{} rappel(s) de mesure non reçue remis par un canal externe.", remises);
        }
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(fixedDelayString = "${telesoin.ordonnanceur.appels-ms:60000}")
    @SchedulerLock(name = "clore-les-appels-sans-reponse",
            lockAtLeastFor = "${telesoin.ordonnanceur.appels-verrou:PT50S}")
    public void cloreLesAppelsSansReponse() {
        int clos = passerUnAppel.cloreLesAppelsSansReponse();
        if (clos > 0) {
            JOURNAL.info("{} appel(s) sans réponse marqué(s) « manqué ».", clos);
        }

        // L'autre bout du même défaut : une conversation que personne n'a raccrochée reste
        // « en cours », donc rejoignable, et le téléphone de l'usager annonce un appel de son
        // équipe des heures après qu'elle a raccroché.
        int abandonnes = passerUnAppel.cloreLesConversationsAbandonnees();
        if (abandonnes > 0) {
            JOURNAL.info("{} conversation(s) abandonnée(s) marquée(s) « terminée ».", abandonnes);
        }
    }
}
