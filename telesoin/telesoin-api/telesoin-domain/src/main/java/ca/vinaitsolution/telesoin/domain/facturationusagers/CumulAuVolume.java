package ca.vinaitsolution.telesoin.domain.facturationusagers;

/**
 * La consommation cumulée d'un item depuis le début de l'année du contrat, au regard du volume annuel du bordereau
 * (entra-id.md, B.2 « Contrôle »; US-630, ADR-0250).
 *
 * <p>Le volume est annuel et le prix est un coût unitaire annuel facturé au douzième : la consommation se compte donc
 * en <strong>usagers-mois</strong>, et le volume annuel en vaut douze fois plus.
 *
 * @param usagersMois    usagers facturables cumulés, mois clos de l'année et mois du relevé compris
 * @param volumeAnnuel   volume annuel du bordereau, ou {@code null} s'il n'est pas saisi
 * @param consommation   pourcentage du volume annuel consommé, ou {@code null} sans volume
 * @param ecartAuProrata usagers-mois au-dessus (positif) ou au-dessous du prorata du volume, ou {@code null}
 * @param alerte         vrai si la consommation atteint le seuil d'alerte de la grille
 */
public record CumulAuVolume(long usagersMois, Long volumeAnnuel, Long consommation, Long ecartAuProrata,
                            boolean alerte) {

    static CumulAuVolume de(long usagersMois, Long volumeAnnuel, int rangDuMois, int seuilDAlerte) {
        if (volumeAnnuel == null || volumeAnnuel == 0) {
            return new CumulAuVolume(usagersMois, volumeAnnuel, null, null, false);
        }
        long consommation = usagersMois * 100 / (volumeAnnuel * 12);
        long ecart = usagersMois - volumeAnnuel * rangDuMois;
        return new CumulAuVolume(usagersMois, volumeAnnuel, consommation, ecart, consommation >= seuilDAlerte);
    }
}
