package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import ca.vinaitsolution.telesoin.domain.communication.Rappel;
import ca.vinaitsolution.telesoin.domain.communication.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Émission des rappels de mesure non reçue, par un canal externe — section 10.6 de l'avis.
 *
 * <p>Ce qui manquait n'était ni la règle, ni la trace, ni le message : {@link CanalCommunication}
 * déclare depuis l'origine ce qu'un canal peut porter, {@link EnvoiNotification} refuse le clinique
 * à la construction, et {@link Rappel} rédige déjà un texte neutre. Ce qui manquait était le fil —
 * <strong>rien n'émettait</strong>. La plateforme consignait des envois qui ne partaient pas.
 *
 * <p>Trois conditions, dans cet ordre, et chacune peut interrompre la série :
 *
 * <ol>
 *   <li>la passerelle est <strong>disponible</strong>. Sans relais configuré, l'absence se dit une
 *       fois plutôt que de produire quatre cents échecs identiques ;</li>
 *   <li>l'heure est <strong>ouvrable</strong> selon l'horaire de l'établissement. C'est tout
 *       l'objet du réglage des rappels : réveiller quelqu'un à trois heures du matin pour une
 *       mesure manquée est le meilleur moyen de lui faire désinstaller l'application ;</li>
 *   <li>l'usager <strong>consent aux communications</strong> (critère 16.18 du Devis, ADR-0028) :
 *       un refus ou une révocation consignés pour la finalité qui les encadre — ou, si
 *       l'établissement l'exige, l'absence d'accord — retirent l'usager de la série, sans trace
 *       d'envoi : rien n'a été tenté ;</li>
 *   <li>la personne a une <strong>adresse au dossier</strong>. Sans quoi il n'y a rien à faire, et
 *       le dire vaut mieux que d'échouer au niveau du relais.</li>
 * </ol>
 *
 * <p>Le message part <strong>neutre</strong>, et cela ne tient pas à la prudence de sa rédaction :
 * le domaine refuse un contenu clinique sur un canal externe. Ce qui arrive dans une boîte aux
 * lettres est une invitation à ouvrir la plateforme — lisible sur un écran verrouillé sans rien
 * apprendre à qui regarde par-dessus l'épaule.
 */
public class NotifierLesMesuresManquees {

    /** Lot d'un passage : l'ordonnanceur repasse, il n'a pas à tout traiter d'un coup. */
    private static final int LOT = 200;

    private final DepotMesuresAttendues depotMesuresAttendues;
    private final DepotUsagers depotUsagers;
    private final HoraireDesRappels horaire;
    private final DepotCommunication depotCommunication;
    private final PasserelleDEnvoi passerelle;
    private final ConsentementsParFinalite consentements;
    private final Clock horloge;

    public NotifierLesMesuresManquees(DepotMesuresAttendues depotMesuresAttendues,
                                      DepotUsagers depotUsagers,
                                      HoraireDesRappels horaire,
                                      DepotCommunication depotCommunication,
                                      PasserelleDEnvoi passerelle, ConsentementsParFinalite consentements,
                                      Clock horloge) {
        this.depotMesuresAttendues = depotMesuresAttendues;
        this.depotUsagers = depotUsagers;
        this.horaire = horaire;
        this.depotCommunication = depotCommunication;
        this.passerelle = passerelle;
        this.consentements = consentements;
        this.horloge = horloge;
    }

    /** @return le nombre de notifications réellement remises, pour le journal d'exploitation */
    public int executer() {
        if (!passerelle.estDisponible()) {
            return 0;
        }

        Instant maintenant = horloge.instant();
        int remises = 0;

        for (MesureAttendue occurrence : depotMesuresAttendues.echuesNonResolues(maintenant, LOT)) {
            ContexteAutorisation systeme = ContexteAutorisation.systeme(occurrence.etablissement());
            Rappel rappel = Rappel.depuis(occurrence, maintenant);

            ReglageDesRappels reglage = horaire.enVigueur(systeme);
            if (!rappel.estPertinentA(maintenant, reglage) || dejaRappele(rappel, reglage)) {
                continue;
            }
            if (!consentements.admet(occurrence.etablissement(), occurrence.usager(),
                    TraitementSoumisAuConsentement.COMMUNICATIONS)) {
                continue;
            }

            Optional<String> adresse = depotUsagers.parIdentifiant(systeme, occurrence.usager())
                    .flatMap(Usager::courriel);
            if (adresse.isEmpty()) {
                continue;
            }

            EnvoiNotification envoi = EnvoiNotification.neutre(rappel, passerelle.canal(),
                    adresse.get(), maintenant);
            PasserelleDEnvoi.ResultatEnvoi resultat = passerelle.envoyer(envoi);

            /*
             * La trace est écrite dans les deux cas, avec le résultat réel.
             *
             * Ne consigner que les réussites laisserait un établissement croire que personne n'a
             * de problème d'adresse — alors que c'est précisément ce qu'il faut voir pour corriger
             * les fiches.
             */
            depotCommunication.consignerEnvoi(envoi.avecLeResultat(resultat.remis()));
            if (resultat.remis()) {
                remises++;
            }
        }
        return remises;
    }

    /**
     * La fenêtre d'un rappel s'ouvre à « échéance − avance » : un envoi réussi depuis ce moment
     * pour la même occurrence suffit. Sans ce contrôle, l'ordonnanceur, qui repasse toutes les
     * quinze minutes, renverrait le même rappel pendant toute la fenêtre.
     */
    private boolean dejaRappele(Rappel rappel, ReglageDesRappels reglage) {
        Instant ouverture = rappel.echeance().minus(reglage.avance());
        return depotCommunication.occurrencesDejaRappelees(rappel.usager(), ouverture)
                .contains(rappel.occurrence());
    }
}
