package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

/**
 * Les faits d'un usager dont courent les durées de conservation, lus dans la base de l'établissement.
 *
 * @param derniereActivite   dernier geste consigné à son sujet (fiche, journal), à défaut l'inscription
 * @param finDuDernierEpisode clôture de son dernier épisode de suivi, absente s'il en a un d'ouvert ou
 *                            s'il n'en a jamais eu : la durée qui en part ne court pas encore
 */
public record FaitsDeLUsager(UUID usager, Instant inscription, Instant derniereActivite,
                             Optional<Instant> finDuDernierEpisode) {

    public FaitsDeLUsager {
        if (usager == null || inscription == null || derniereActivite == null || finDuDernierEpisode == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.faits-usager-portent-identifiant-dates",
                    "Les faits d'un usager portent son identifiant et ses dates.");
        }
    }

    /** Le jour, au calendrier de l'établissement, dont court une durée partant de ce point. */
    public Optional<LocalDate> depart(PointDeDepart point, ZoneId zone) {
        Optional<Instant> instant = switch (point) {
            case INSCRIPTION -> Optional.of(inscription);
            case DERNIERE_ACTIVITE -> Optional.of(derniereActivite);
            case FIN_DU_DERNIER_EPISODE -> finDuDernierEpisode;
            case DATE_DE_L_ENTREE, DATE_DU_DEPOT -> Optional.empty();
        };
        return instant.map(moment -> LocalDate.ofInstant(moment, zone));
    }
}
