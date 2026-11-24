package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Set;

/**
 * Port de lecture étroit des dossiers archivés (ADR-0092) : ce que la garde de lecture seule et les listes
 * courantes ont besoin de savoir, et rien de plus.
 */
public interface DossiersEnLectureSeule {

    /** Aucun dossier archivé : tout dossier s'écrit, et les listes n'écartent rien. */
    DossiersEnLectureSeule AUCUN = new DossiersEnLectureSeule() {
        @Override
        public boolean estArchive(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
            return false;
        }

        @Override
        public Set<IdentifiantUsager> archives(IdentifiantEtablissement etablissement) {
            return Set.of();
        }
    };

    /** Vrai si le dossier de cet usager de cet établissement est archivé. */
    boolean estArchive(IdentifiantEtablissement etablissement, IdentifiantUsager usager);

    /** Les usagers archivés de l'établissement. */
    Set<IdentifiantUsager> archives(IdentifiantEtablissement etablissement);
}
