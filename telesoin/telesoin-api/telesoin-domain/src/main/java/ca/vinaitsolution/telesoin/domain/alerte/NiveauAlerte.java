package ca.vinaitsolution.telesoin.domain.alerte;

/**
 * Niveaux d'alerte, du moins au plus prioritaire (section 10.2 de l'avis : « définir plusieurs
 * niveaux d'alertes »).
 *
 * <p>Les valeurs et leur ordre sont codés : c'est la priorisation clinique que les règles d'alerte
 * communes désignent et que la file trie en base (ADR-0108). Ce que l'établissement en règle vit
 * ailleurs : le libellé affiché (clés {@code alerte.niveau.*} des libellés de l'interface) et le délai
 * de prise en charge (paramètres du module {@code telesurveillance}); le délai porté ici n'est que la
 * valeur livrée de ce paramètre.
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
