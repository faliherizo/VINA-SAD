package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Port de lecture des usagers que désignent les identifiants d'un fichier du RSIPA (ADR-0177), en deux interrogations
 * pour tout le fichier, bornées à l'établissement du contexte. Aucune recherche par nom : un nom n'apparie pas.
 */
public interface RepertoireRsipaDesUsagers {

    /** L'usager de chaque NAM connu du registre. */
    Map<NumeroAssuranceMaladie, UsagerApparie> parNams(ContexteAutorisation contexte,
                                                      Collection<NumeroAssuranceMaladie> nams);

    /**
     * Les usagers qui portent chaque identifiant, attribué par ce système source (code ou code externe de la valeur
     * du référentiel {@code systeme-source}).
     */
    Map<String, List<UsagerApparie>> parIdentifiantsSources(ContexteAutorisation contexte, String systemeSource,
                                                           Collection<String> identifiants);
}
