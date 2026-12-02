package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.util.Optional;

/**
 * Les seuils de travail d'un lieu (US-583, ADR-0185) : repos minimal entre deux journées, heures maximales par jour et
 * par semaine. Lus dans les paramètres du module « planification », surchargés au besoin par territoire ou par unité
 * — c'est la portée « groupe » de la convention. Un seuil absent n'est pas contrôlé.
 */
public record ReglesDeTravail(Optional<Duration> reposMinimal, Optional<Duration> maximumParJour,
                              Optional<Duration> maximumParSemaine) {

    public ReglesDeTravail {
        reposMinimal = valide(reposMinimal);
        maximumParJour = valide(maximumParJour);
        maximumParSemaine = valide(maximumParSemaine);
    }

    /** Aucune règle : rien n'est contrôlé. */
    public static ReglesDeTravail aucune() {
        return new ReglesDeTravail(Optional.empty(), Optional.empty(), Optional.empty());
    }

    /** Des seuils en heures; zéro veut dire « pas de règle ». */
    public static ReglesDeTravail enHeures(long repos, long parJour, long parSemaine) {
        return new ReglesDeTravail(heures(repos), heures(parJour), heures(parSemaine));
    }

    public boolean sontVides() {
        return reposMinimal.isEmpty() && maximumParJour.isEmpty() && maximumParSemaine.isEmpty();
    }

    private static Optional<Duration> heures(long heures) {
        if (heures < 0) {
            throw negative();
        }
        return heures == 0 ? Optional.empty() : Optional.of(Duration.ofHours(heures));
    }

    private static Optional<Duration> valide(Optional<Duration> seuil) {
        Optional<Duration> lu = seuil == null ? Optional.empty() : seuil;
        if (lu.filter(duree -> duree.isNegative() || duree.isZero()).isPresent()) {
            throw negative();
        }
        return lu;
    }

    private static RegleMetierViolee negative() {
        return new RegleMetierViolee("refus.domaine.planification.regle-de-travail-duree-positive",
                "Une règle de travail se dit en durée positive; zéro veut dire qu'il n'y en a pas.");
    }
}
