package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Un point sur la Terre, en degrés décimaux (WGS 84), tel que le géocodeur et le moteur d'itinéraires l'entendent. */
public record Coordonnees(double latitude, double longitude) {

    public Coordonnees {
        if (Double.isNaN(latitude) || latitude < -90 || latitude > 90) {
            throw new RegleMetierViolee("refus.domaine.route.latitude-comprise-entre-90-90-degres",
                    "La latitude est comprise entre -90 et 90 degrés.");
        }
        if (Double.isNaN(longitude) || longitude < -180 || longitude > 180) {
            throw new RegleMetierViolee("refus.domaine.route.longitude-comprise-entre-180-180-degres",
                    "La longitude est comprise entre -180 et 180 degrés.");
        }
    }
}
