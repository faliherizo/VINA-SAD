package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Lecture des ciblages des types de plan (ADR-0056) : ce que la rédaction consulte, sans pouvoir écrire.
 */
@FunctionalInterface
public interface LectureDesCiblagesDesTypesDePlan {

    /** La définition la plus récente de chaque type de plan que l'établissement a ciblé. */
    List<CiblageDuTypeDePlan> enVigueur(IdentifiantEtablissement etablissement);
}
