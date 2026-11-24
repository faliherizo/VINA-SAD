package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Ce qu'un dossier archivé admet encore (Devis 16.19, ADR-0092) : la lecture, et la gouvernance de sa
 * conservation. Tout autre acte sur le dossier d'un usager archivé est une écriture, refusée.
 *
 * <p>La classification se lit sur l'acte journalisé, que chaque cas d'utilisation sur un usager déclare déjà
 * (ADR-0031) : un acte de lecture se nomme par son verbe — consulter, télécharger, exporter, lire, apercevoir,
 * suivre, extraire. Refus par défaut : un acte nouveau, quel que soit son nom, est une écriture tant qu'il ne
 * commence pas par l'un de ces verbes, ou ne figure pas nommément parmi les actes de gouvernance admis.
 */
public final class LectureSeuleDesArchives {

    private static final List<String> VERBES_DE_LECTURE = List.of("CONSULTER_", "TELECHARGER_", "EXPORTER_",
            "LIRE_", "APERCEVOIR_", "SUIVRE_", "EXTRAIRE_");

    /**
     * Les gels se posent et se lèvent sur un dossier archivé — un gel retient sa destruction future; une question
     * à l'assistant lit le dossier sans y rien écrire.
     */
    private static final Set<ActeJournalise> ADMIS = EnumSet.of(ActeJournalise.POSER_UN_GEL,
            ActeJournalise.LEVER_UN_GEL, ActeJournalise.POSER_UNE_QUESTION);

    private LectureSeuleDesArchives() {
    }

    /** Vrai si cet acte reste permis sur le dossier d'un usager archivé. */
    public static boolean admet(ActeJournalise acte) {
        return ADMIS.contains(acte) || VERBES_DE_LECTURE.stream().anyMatch(acte.name()::startsWith);
    }
}
