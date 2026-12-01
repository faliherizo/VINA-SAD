package ca.vinaitsolution.telesoin.domain.dictionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Période de validité d'une définition ou d'une correspondance (critère 11.4 du Devis, ADR-0034), en dates
 * du calendrier de l'établissement : du premier jour inclus au dernier jour exclu.
 *
 * <p>La fin est facultative — une définition en vigueur n'a pas encore de fin. Elle se ferme, elle ne
 * s'efface pas : un rapport d'il y a deux ans doit pouvoir dire sous quel code un service était alors
 * transmis.
 *
 * @param au premier jour où elle ne vaut plus, ou {@code null} si elle vaut encore
 */
public record PeriodeDeValidite(LocalDate du, LocalDate au) {

    public PeriodeDeValidite {
        if (du == null) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.periode-validite-premier-jour",
                    "Une période de validité a un premier jour.");
        }
        if (au != null && !au.isAfter(du)) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.fin-periode-validite-suit-premier-jour",
                    "La fin d'une période de validité suit son premier jour.");
        }
    }

    public static PeriodeDeValidite depuis(LocalDate du) {
        return new PeriodeDeValidite(du, null);
    }

    public Optional<LocalDate> fin() {
        return Optional.ofNullable(au);
    }

    /** Vrai si la période vaut ce jour-là. */
    public boolean couvre(LocalDate jour) {
        return !jour.isBefore(du) && (au == null || jour.isBefore(au));
    }

    /** Vrai si les deux périodes ont au moins un jour en commun. */
    public boolean chevauche(PeriodeDeValidite autre) {
        boolean commenceAvantLaFinDeLAutre = autre.au == null || du.isBefore(autre.au);
        boolean finitApresLeDebutDeLAutre = au == null || au.isAfter(autre.du);
        return commenceAvantLaFinDeLAutre && finitApresLeDebutDeLAutre;
    }

    /** La même période, close ce jour-là; refusée si elle l'est déjà plus tôt, ou si ce jour la viderait. */
    public PeriodeDeValidite fermerLe(LocalDate jour) {
        if (au != null && !jour.isBefore(au)) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.periode-deja-close",
                    "Cette période est déjà close le {{au}}.",
                    ParametreDeRefus.texte("au", String.valueOf(au)));
        }
        return new PeriodeDeValidite(du, jour);
    }
}
