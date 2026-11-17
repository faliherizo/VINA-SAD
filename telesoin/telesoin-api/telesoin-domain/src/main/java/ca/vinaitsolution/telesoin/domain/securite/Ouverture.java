package ca.vinaitsolution.telesoin.domain.securite;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Ouverture d'un événement au registre : son intitulé, le moment où le fournisseur en a pris
 * connaissance (rubrique iv de 10.23.05 b) et, s'il vient de la détection, la détection qualifiée.
 *
 * <p>La prise de connaissance peut précéder l'ouverture — un courriel lu la veille au soir —, jamais la
 * suivre : c'est d'elle que court le délai de signalement « immédiat ».
 *
 * @param detection détection à l'origine de l'événement, ou {@code null} pour une saisie de l'exploitation
 */
public record Ouverture(String titre, Instant priseDeConnaissance, UUID detection, Signature signature) {

    public static final int LONGUEUR_DU_TITRE = 200;

    public Ouverture {
        titre = Textes.exiger(titre, "l'intitulé de l'événement");
        if (titre.length() > LONGUEUR_DU_TITRE) {
            throw new EvenementDeSecuriteInvalide(
                    "L'intitulé dépasse %d caractères : les circonstances se décrivent au signalement."
                            .formatted(LONGUEUR_DU_TITRE));
        }
        if (priseDeConnaissance == null || signature == null) {
            throw new EvenementDeSecuriteInvalide(
                    "La date de prise de connaissance (10.23.05 b iv) et la signature sont exigées.");
        }
        if (priseDeConnaissance.isAfter(signature.a())) {
            throw new EvenementDeSecuriteInvalide("La prise de connaissance ne peut pas suivre l'ouverture de l'événement.");
        }
    }

    public Optional<UUID> detectionEventuelle() {
        return Optional.ofNullable(detection);
    }
}
