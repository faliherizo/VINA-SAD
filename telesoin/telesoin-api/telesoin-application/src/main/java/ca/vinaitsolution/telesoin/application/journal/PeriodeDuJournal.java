package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Bornes d'une lecture du journal, communes à la consultation et à l'export : ce qu'on voit à
 * l'écran est exactement ce qu'on emporte.
 */
public final class PeriodeDuJournal {

    /** Au-delà, la lecture devient une extraction, qui a son propre chemin. */
    static final Duration PERIODE_MAXIMALE = Duration.ofDays(400);

    private final ParametresDEtablissement parametres;
    private final Clock horloge;

    public PeriodeDuJournal(ParametresDEtablissement parametres, Clock horloge) {
        this.parametres = parametres;
        this.horloge = horloge;
    }

    public record Bornes(Instant debut, Instant fin) {
    }

    public Bornes resoudre(ContexteAutorisation contexte, Instant depuis, Instant jusqua) {
        Instant fin = jusqua == null ? horloge.instant() : jusqua;
        // DYN-05 : la période proposée par défaut est un paramètre de l'établissement.
        Instant debut = depuis == null
                ? fin.minus(Duration.ofDays(parametres.enVigueur(contexte.etablissement(), "plateforme")
                        .entier("journalPeriodeParDefautJours")))
                : depuis;
        if (!debut.isBefore(fin)) {
            throw new RegleMetierViolee("refus.application.journal.debut-periode-precede-fin",
                    "Le début de la période précède sa fin.");
        }
        if (Duration.between(debut, fin).compareTo(PERIODE_MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.application.journal.consultation-couvre-plus-jours-dela-utilisez-extraction",
                    "Une consultation couvre au plus {{periodeMaximale}} jours; au-delà, utilisez l'extraction.",
                    ParametreDeRefus.texte("periodeMaximale", String.valueOf(PERIODE_MAXIMALE.toDays())));
        }
        return new Bornes(debut, fin);
    }
}
