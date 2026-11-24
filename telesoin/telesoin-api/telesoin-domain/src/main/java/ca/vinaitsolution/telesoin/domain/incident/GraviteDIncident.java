package ca.vinaitsolution.telesoin.domain.incident;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

/**
 * La priorité d'un incident d'exploitation, telle que la règle d'alerte la déclare par son étiquette
 * {@code gravite} (Devis 14.2, 14.4; Contrat 10.19.03; ADR-0100).
 *
 * <p>Seule la résolution des P1 et P2 se mesure en heures d'horloge (3 h, Contrat 10.19.03); celle des P3 et des P4
 * se compte en heures de soutien, dont le calendrier n'est pas fixé (Q-14.2) : aucune cible n'est donc calculée pour
 * elles, plutôt qu'une cible fausse. Une alerte sans gravité reconnue n'est pas rejetée — l'incident existe — mais
 * dite non qualifiée.
 */
public enum GraviteDIncident {
    P1(Duration.ofHours(3)),
    P2(Duration.ofHours(3)),
    P3(null),
    P4(null),
    NON_QUALIFIEE(null);

    private final Duration cibleDeRetablissement;

    GraviteDIncident(Duration cibleDeRetablissement) {
        this.cibleDeRetablissement = cibleDeRetablissement;
    }

    /** La gravité que porte l'étiquette d'une alerte; {@link #NON_QUALIFIEE} si elle manque ou n'est pas reconnue. */
    public static GraviteDIncident deLEtiquette(String etiquette) {
        return Arrays.stream(values()).filter(gravite -> gravite != NON_QUALIFIEE)
                .filter(gravite -> gravite.name().equalsIgnoreCase(etiquette == null ? "" : etiquette.strip()))
                .findFirst().orElse(NON_QUALIFIEE);
    }

    /** Le délai de rétablissement contractuel en heures d'horloge, s'il en est un. */
    public Optional<Duration> cibleDeRetablissement() {
        return Optional.ofNullable(cibleDeRetablissement);
    }
}
