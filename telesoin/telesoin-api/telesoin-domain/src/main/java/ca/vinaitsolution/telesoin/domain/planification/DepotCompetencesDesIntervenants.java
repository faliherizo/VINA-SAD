package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Port des compétences reconnues aux intervenants (ADR-0040), toujours lues dans l'établissement du contexte. */
public interface DepotCompetencesDesIntervenants {

    /** Les compétences d'un intervenant, dans l'ordre où elles lui ont été reconnues. */
    List<CompetenceDIntervenant> de(ContexteAutorisation contexte, String intervenant);

    /** Les compétences de chacun de ces intervenants, lues en une fois; un intervenant sans compétence a un ensemble vide. */
    Map<String, Set<IdentifiantValeur>> deChacun(ContexteAutorisation contexte, Collection<String> intervenants);

    /** Reconnaît la compétence; sans effet si elle l'est déjà. */
    void attribuer(CompetenceDIntervenant competence);

    /** Retire la compétence; faux si l'intervenant ne la détenait pas. */
    boolean retirer(ContexteAutorisation contexte, String intervenant, IdentifiantValeur competence);
}
