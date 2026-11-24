package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Registre des dossiers archivés (ADR-0092), en ajout seul : un dossier s'archive une fois, et la base refuse
 * toute modification ou suppression hors de la destruction de l'usager ou de l'établissement.
 */
public interface DepotArchives extends DossiersEnLectureSeule {

    /** Inscrit l'archivage; refusé si le dossier est déjà archivé. */
    void archiver(DossierArchive archive);

    /** L'archivage du dossier de cet usager, s'il relève de cet établissement. */
    Optional<DossierArchive> de(IdentifiantEtablissement etablissement, UUID usager);

    /** Les dossiers archivés de l'établissement, du plus récent au plus ancien. */
    List<DossierArchive> de(IdentifiantEtablissement etablissement);
}
