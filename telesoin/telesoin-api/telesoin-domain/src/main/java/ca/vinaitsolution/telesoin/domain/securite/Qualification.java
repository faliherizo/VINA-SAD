package ca.vinaitsolution.telesoin.domain.securite;

import java.util.Optional;
import java.util.UUID;

/**
 * Décision d'une personne sur une détection, motivée et signée.
 *
 * <p>Le motif est exigé dans les deux sens : écarter sans dire pourquoi ne se relit pas, et ouvrir sans
 * le dire laisse l'organisme deviner ce qui a fait d'une alerte un événement.
 *
 * @param evenement l'événement ouvert, exigé si et seulement si la détection est ouverte
 */
public record Qualification(DecisionDeQualification decision, String motif, UUID evenement, Signature signature) {

    public Qualification {
        if (decision == null || signature == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.qualification-porte-decision-signature",
                    "Une qualification porte sa décision et sa signature.");
        }
        motif = Textes.exiger(motif, "le motif de la qualification");
        if ((decision == DecisionDeQualification.OUVERTE) != (evenement != null)) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.detection-ouverte-designe-evenement-ouvert-detection-ecartee",
                    "Une détection ouverte désigne l'événement ouvert; une détection écartée n'en désigne "
                    + "aucun.");
        }
    }

    public Optional<UUID> evenementEventuel() {
        return Optional.ofNullable(evenement);
    }
}
