package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;

/**
 * Nombre d'échecs consécutifs qui verrouille un compte, et durée du verrouillage (devis 18.14).
 *
 * <p>Fixés par l'établissement, dans des bornes que la plateforme impose : sous trois échecs, une
 * faute de frappe répétée bloquerait le personnel; au-delà de dix, la force brute redevient
 * praticable. Un verrouillage plus court que cinq minutes ne ralentit personne.
 */
public record SeuilsDeVerrouillage(int echecs, Duration duree) {

    public static final int ECHECS_MINIMUM = 3;
    public static final int ECHECS_MAXIMUM = 10;
    public static final Duration DUREE_MINIMALE = Duration.ofMinutes(5);
    public static final Duration DUREE_MAXIMALE = Duration.ofHours(24);

    /** Valeurs d'avant le paramétrage : cinq échecs, quinze minutes. */
    public static final SeuilsDeVerrouillage PAR_DEFAUT =
            new SeuilsDeVerrouillage(CompteUtilisateur.ECHECS_AVANT_VERROUILLAGE,
                    CompteUtilisateur.DUREE_DE_VERROUILLAGE);

    public SeuilsDeVerrouillage {
        if (echecs < ECHECS_MINIMUM || echecs > ECHECS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.identite.verrouillage-intervient-entre-echecs-consecutifs",
                    "Le verrouillage intervient entre {{echecsMinimum}} et {{echecsMaximum}} échecs consécutifs.",
                    ParametreDeRefus.texte("echecsMinimum", String.valueOf(ECHECS_MINIMUM)),
                    ParametreDeRefus.texte("echecsMaximum", String.valueOf(ECHECS_MAXIMUM)));
        }
        if (duree == null || duree.compareTo(DUREE_MINIMALE) < 0 || duree.compareTo(DUREE_MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.domaine.identite.verrouillage-dure-cinq-minutes-vingt-quatre",
                    "Un verrouillage dure de cinq minutes à vingt-quatre heures.");
        }
    }
}
