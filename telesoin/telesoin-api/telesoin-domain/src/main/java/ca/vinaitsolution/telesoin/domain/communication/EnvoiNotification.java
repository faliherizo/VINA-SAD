package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Trace d'une notification émise (section 10.6 : « comment la journalisation des communications est
 * assurée »).
 *
 * <p>Fait en écriture seule. La validation ici est la garantie technique de la décision AD-18 : un
 * envoi par un canal externe portant du contenu clinique est <strong>refusé à la construction</strong>,
 * et non simplement déconseillé. Une règle qui dépend de la vigilance finit toujours par céder.
 */
public record EnvoiNotification(UUID identifiant, IdentifiantUsager usager,
                                IdentifiantEtablissement etablissement, CanalCommunication canal,
                                String destinataire, String message, boolean contientDuClinique,
                                Instant emisA, boolean remis, UUID occurrence) {

    /**
     * Envoi sans occurrence de mesure : un message qui ne rappelle aucune échéance.
     *
     * <p>L'occurrence n'a de sens que pour un rappel; c'est elle qui empêche de rappeler deux fois
     * la même mesure, l'ordonnanceur repassant toutes les quinze minutes dans une fenêtre qui peut
     * durer des heures.
     */
    public EnvoiNotification(UUID identifiant, IdentifiantUsager usager,
                             IdentifiantEtablissement etablissement, CanalCommunication canal,
                             String destinataire, String message, boolean contientDuClinique,
                             Instant emisA, boolean remis) {
        this(identifiant, usager, etablissement, canal, destinataire, message, contientDuClinique,
                emisA, remis, null);
    }

    public EnvoiNotification {
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.communication.envoi-porte-toujours-usager-etablissement",
                    "Un envoi porte toujours son usager et son établissement.");
        }
        if (canal == null) {
            throw new RegleMetierViolee("refus.domaine.communication.canal-envoi-obligatoire",
                    "Le canal d'envoi est obligatoire.");
        }
        if (emisA == null) {
            throw new RegleMetierViolee("refus.domaine.communication.horodatage-emission-obligatoire",
                    "L'horodatage d'émission est obligatoire.");
        }
        if (contientDuClinique && !canal.peutPorterDuContenuClinique()) {
            throw new RegleMetierViolee("refus.domaine.communication.canal-peut-porter-contenu-clinique-transite-infrastructure",
                    "Le canal « {{canal}} » ne peut pas porter de contenu clinique : il transite par une infrastructure tierce et reste lisible sur un écran verrouillé.",
                    ParametreDeRefus.texte("canal", String.valueOf(canal.libelle())));
        }
    }

    /**
     * Le même envoi, une fois le transport tenté.
     *
     * <p>« Remis » était posé à vrai d'avance, du temps où rien n'émettait : la trace disait donc
     * que tout arrivait, et une adresse invalide restait invisible. Le drapeau ne vaut plus que ce
     * que la passerelle a rapporté.
     */
    public EnvoiNotification avecLeResultat(boolean transportAbouti) {
        return new EnvoiNotification(identifiant, usager, etablissement, canal, destinataire,
                message, contientDuClinique, emisA, transportAbouti, occurrence);
    }
}
