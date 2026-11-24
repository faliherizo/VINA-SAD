package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.domain.conservation.DossierArchiveEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.conservation.DossiersEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.conservation.LectureSeuleDesArchives;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

/**
 * La garde de lecture seule des dossiers archivés (Devis 16.19, ADR-0092) : un acte qui écrit au dossier d'un
 * usager archivé est refusé, par une exception métier typée.
 *
 * <p>Elle est appliquée en un seul point, à tout cas d'utilisation qui désigne un usager et déclare son acte
 * journalisé — l'aspect de l'infrastructure qui la pose ne la recopie dans aucun cas d'utilisation, et un cas
 * ajouté demain est gardé sans qu'on y pense. Un test d'architecture vérifie que chaque cas d'utilisation qui
 * désigne un usager déclare cet acte. Sa signature ne commence pas par un contexte d'autorisation : la garde des
 * modules ne s'y applique pas, la lecture seule tenant même si l'établissement n'offre plus la conservation.
 */
public class GardeDesDossiersArchives {

    private final DossiersEnLectureSeule archives;

    public GardeDesDossiersArchives(DossiersEnLectureSeule archives) {
        this.archives = archives;
    }

    /**
     * Laisse passer une lecture, ou une écriture sur un dossier qui n'est pas archivé.
     *
     * @throws DossierArchiveEnLectureSeule si l'acte écrit au dossier archivé de cet usager
     */
    public void exigerModifiable(ActeJournalise acte, IdentifiantEtablissement etablissement,
                                 IdentifiantUsager usager) {
        if (!LectureSeuleDesArchives.admet(acte) && archives.estArchive(etablissement, usager)) {
            throw new DossierArchiveEnLectureSeule();
        }
    }
}
