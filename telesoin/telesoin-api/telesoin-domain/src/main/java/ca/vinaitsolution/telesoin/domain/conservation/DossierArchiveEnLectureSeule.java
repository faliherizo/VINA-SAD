package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Refus d'une écriture au dossier d'un usager archivé (ADR-0092) : la conservation semi-active ne se lit plus
 * qu'en lecture seule. Le dossier se relit par son paquet d'archive; il ne se rouvre pas.
 */
public class DossierArchiveEnLectureSeule extends RegleMetierViolee {

    public DossierArchiveEnLectureSeule() {
        super("refus.domaine.conservation.dossier-archive-en-lecture-seule",
                "Le dossier de cet usager est archivé (conservation semi-active) : il est en lecture seule, et rien ne "
                + "peut plus y être ajouté ni modifié.");
    }
}
