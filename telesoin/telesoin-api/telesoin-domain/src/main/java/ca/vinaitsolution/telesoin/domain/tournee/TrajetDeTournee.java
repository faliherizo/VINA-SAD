package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Le trajet du jour que la tournée emporte pour la carte de l'appareil (critère 6.4, ADR-0104) : le point de départ,
 * les visites dans l'ordre de la route planifiée avec leur position, et le tracé sur le réseau routier.
 *
 * <p>Minimisation : la position d'une visite n'est que la localisation de l'adresse déjà emportée avec elle; aucun
 * nom, aucun renseignement de santé. Une visite que le paquet n'emporte pas (annulée, d'un autre) n'y figure pas, et
 * le tracé — qui y mènerait — est alors laissé de côté.
 */
public record TrajetDeTournee(Position depart, List<Arret> arrets, Optional<String> trace) {

    /** Un point, en degrés décimaux (WGS 84). */
    public record Position(double latitude, double longitude) {
    }

    /** Une visite de la route, à son rang. */
    public record Arret(UUID occurrence, Position lieu) {
    }

    public TrajetDeTournee {
        if (depart == null || arrets == null || arrets.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.tournee.trajet-tournee-part-point-compte-moins-visite",
                    "Un trajet de tournée part d'un point et compte au moins une visite.");
        }
        arrets = List.copyOf(arrets);
        trace = trace == null ? Optional.empty() : trace.filter(texte -> !texte.isBlank());
    }

    /**
     * Le trajet réduit aux visites que le paquet emporte. Si une visite en est retirée, le tracé l'est aussi : il
     * conduirait à un lieu que l'appareil n'a pas à connaître. Aucun trajet s'il ne reste aucune visite.
     */
    public Optional<TrajetDeTournee> restreintA(Set<UUID> emportees) {
        List<Arret> gardes = arrets.stream().filter(arret -> emportees.contains(arret.occurrence())).toList();
        if (gardes.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new TrajetDeTournee(depart, gardes,
                gardes.size() == arrets.size() ? trace : Optional.empty()));
    }
}
