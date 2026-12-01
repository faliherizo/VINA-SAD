package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.util.Optional;

/**
 * Un paramètre suivi par un protocole : à quelle fréquence il est attendu, avec quelle tolérance, et
 * dans quelles bornes de référence.
 *
 * <p>Les bornes portées ici sont celles <strong>du protocole</strong>, appliquées à l'inscription.
 * Elles servent de point de départ ; les seuils d'un usager donné en divergent ensuite librement
 * (section 10.2 de l'avis : « personnaliser les seuils par usager »).
 */
public record ParametreSuivi(Parametre parametre, Duration frequence, Duration tolerance,
                             Seuil seuilDeReference) {

    public ParametreSuivi {
        if (parametre == null) {
            throw new RegleMetierViolee("refus.domaine.protocole.parametre-suivi-obligatoire",
                    "Le paramètre suivi est obligatoire.");
        }
        if (frequence == null || frequence.isZero() || frequence.isNegative()) {
            throw new RegleMetierViolee("refus.domaine.protocole.frequence-mesure-doit-etre-strictement-positive",
                    "La fréquence de mesure de {{parametre}} doit être strictement positive.",
                    ParametreDeRefus.texte("parametre", String.valueOf(parametre.libelle())));
        }
        if (tolerance == null || tolerance.isNegative()) {
            throw new RegleMetierViolee("refus.domaine.protocole.tolerance-peut-etre-negative",
                    "La tolérance de {{parametre}} ne peut pas être négative.",
                    ParametreDeRefus.texte("parametre", String.valueOf(parametre.libelle())));
        }
        // Une tolérance qui dépasse la demi-période fait se chevaucher deux occurrences : une même
        // mesure pourrait alors satisfaire indifféremment l'une ou l'autre, et le taux de
        // transmission deviendrait ininterprétable.
        if (tolerance.compareTo(frequence.dividedBy(2)) > 0) {
            throw new RegleMetierViolee("refus.domaine.protocole.tolerance-depasse-moitie-frequence-deux-echeances-chevaucheraient",
                    "La tolérance de {{parametre}} dépasse la moitié de sa fréquence : deux échéances se chevaucheraient et le taux de transmission perdrait son sens.",
                    ParametreDeRefus.texte("parametre", String.valueOf(parametre.libelle())));
        }
    }

    public Optional<Seuil> seuilEventuel() {
        return Optional.ofNullable(seuilDeReference);
    }
}
