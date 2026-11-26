package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * La disponibilité qu'un partenaire déclare pour une période (critère 8.4, ADR-0077) : combien de nouvelles prises en
 * charge il peut accepter du premier au dernier jour, et une précision. En ajout seul : une nouvelle déclaration
 * s'ajoute, et la plus récente qui couvre un jour fait foi pour ce jour.
 *
 * @param places    les nouvelles prises en charge que le partenaire peut accepter; zéro dit qu'il n'en prend aucune
 * @param precision une précision, en clair; {@code null} si aucune
 */
public record DisponibiliteDuPartenaire(UUID identifiant, IdentifiantEtablissement etablissement, UUID partenaire,
                                        LocalDate du, LocalDate au, int places, String precision, String par,
                                        Instant le) {

    static final int JOURS_MAXIMUM = 366;
    static final int PLACES_MAXIMUM = 10_000;
    static final int PRECISION_MAXIMALE = 500;

    public DisponibiliteDuPartenaire {
        if (identifiant == null || etablissement == null || partenaire == null || du == null || au == null
                || par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.disponibilite-nomme-son-partenaire-sa-periode",
                    "Une disponibilité nomme son partenaire, sa période, son auteur et sa date.");
        }
        if (au.isBefore(du) || ChronoUnit.DAYS.between(du, au) >= JOURS_MAXIMUM) {
            throw new RegleMetierViolee("La période va du premier au dernier jour, %d jours au plus."
                    .formatted(JOURS_MAXIMUM));
        }
        if (places < 0 || places > PLACES_MAXIMUM) {
            throw new RegleMetierViolee("Le nombre de places va de 0 à %d.".formatted(PLACES_MAXIMUM));
        }
        precision = precision == null || precision.isBlank() ? null : precision.strip();
        if (precision != null && precision.length() > PRECISION_MAXIMALE) {
            throw new RegleMetierViolee("La précision tient en %d caractères.".formatted(PRECISION_MAXIMALE));
        }
    }

    public boolean couvre(LocalDate jour) {
        return !jour.isBefore(du) && !jour.isAfter(au);
    }

    /** La déclaration qui fait foi ce jour-là : la plus récente qui le couvre. */
    public static Optional<DisponibiliteDuPartenaire> enVigueurLe(List<DisponibiliteDuPartenaire> declarees,
                                                                  LocalDate jour) {
        return declarees.stream().filter(une -> une.couvre(jour))
                .max(Comparator.comparing(DisponibiliteDuPartenaire::le));
    }
}
