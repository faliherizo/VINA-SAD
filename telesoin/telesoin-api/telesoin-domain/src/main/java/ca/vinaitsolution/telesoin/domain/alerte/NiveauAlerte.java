package ca.vinaitsolution.telesoin.domain.alerte;

/**
 * Niveaux d'alerte, du moins au plus prioritaire (section 10.2 de l'avis : « définir plusieurs
 * niveaux d'alertes »). Le délai de prise en charge attendu sert à l'escalade automatique.
 */
public enum NiveauAlerte {
    INFORMATION(1, 48 * 60),
    VIGILANCE(2, 24 * 60),
    URGENTE(3, 4 * 60),
    CRITIQUE(4, 60);

    private final int priorite;
    private final int delaiPriseEnChargeMinutes;

    NiveauAlerte(int priorite, int delaiPriseEnChargeMinutes) {
        this.priorite = priorite;
        this.delaiPriseEnChargeMinutes = delaiPriseEnChargeMinutes;
    }

    public int priorite() {
        return priorite;
    }

    public int delaiPriseEnChargeMinutes() {
        return delaiPriseEnChargeMinutes;
    }

    public boolean estPlusPrioritaireQue(NiveauAlerte autre) {
        return priorite > autre.priorite;
    }
}
