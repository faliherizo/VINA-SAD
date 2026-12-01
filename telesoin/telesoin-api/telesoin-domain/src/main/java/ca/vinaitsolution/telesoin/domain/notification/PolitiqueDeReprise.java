package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;

/**
 * La reprise d'une livraison échouée, à délai croissant (ADR-0095) : le délai double à chaque échec, plafonné, et
 * l'envoi est abandonné après un nombre fixe de tentatives. Une passerelle saturée n'est donc pas assaillie, et un
 * envoi qui ne passera jamais ne tourne pas sans fin.
 */
public record PolitiqueDeReprise(Duration premierDelai, Duration delaiMaximal, int tentativesMaximales) {

    /** Trente secondes, puis une, deux, quatre minutes… jusqu'à une heure; abandon à la huitième tentative. */
    public static final PolitiqueDeReprise PAR_DEFAUT = new PolitiqueDeReprise(Duration.ofSeconds(30),
            Duration.ofHours(1), 8);

    /* 2^20 fois le premier délai dépasse de loin tout plafond raisonnable : au-delà, le décalage déborderait. */
    private static final int DOUBLEMENTS_MAXIMAUX = 20;

    public PolitiqueDeReprise {
        if (premierDelai == null || delaiMaximal == null || premierDelai.isNegative() || premierDelai.isZero()
                || delaiMaximal.compareTo(premierDelai) < 0) {
            throw new RegleMetierViolee("refus.domaine.notification.delai-reprise-positif-plafond-lui-inferieur",
                    "Le délai de reprise est positif, et le plafond ne lui est pas inférieur.");
        }
        if (tentativesMaximales < 1) {
            throw new RegleMetierViolee("refus.domaine.notification.envoi-tente-moins-fois",
                    "Un envoi se tente au moins une fois.");
        }
    }

    /** Le délai avant la tentative qui suit la n-ième (n ≥ 1). */
    public Duration delaiApres(int tentatives) {
        int doublements = Math.min(Math.max(tentatives, 1) - 1, DOUBLEMENTS_MAXIMAUX);
        Duration delai = premierDelai.multipliedBy(1L << doublements);
        return delai.compareTo(delaiMaximal) > 0 ? delaiMaximal : delai;
    }

    public boolean estEpuisee(int tentatives) {
        return tentatives >= tentativesMaximales;
    }
}
