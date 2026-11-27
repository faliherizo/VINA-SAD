package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * La valeur du dossier qu'un appareil a emportée pour préremplir une question hors ligne (critère 6.8, ADR-0143), telle
 * qu'il la renvoie au rejeu : la valeur lue au paquet de tournée, et l'instant de cette lecture.
 *
 * <p>Elle ne sert qu'à comparer : le serveur relit toujours lui-même la valeur courante, sous les droits de la personne
 * qui synchronise; ce qu'annonce l'appareil ne s'écrit jamais au dossier à ce titre.
 *
 * @param valeur la valeur du dossier lue en composant le paquet
 * @param lueA   l'instant de cette lecture, celui que l'écran a cité (« valeur du dossier au … »)
 */
public record ValeurDuDossierEmportee(String valeur, Instant lueA) {

    public ValeurDuDossierEmportee {
        if (valeur == null || lueA == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.valeur-emportee-datee",
                    "Une valeur du dossier emportée porte sa valeur et l'instant de sa lecture.");
        }
    }
}
