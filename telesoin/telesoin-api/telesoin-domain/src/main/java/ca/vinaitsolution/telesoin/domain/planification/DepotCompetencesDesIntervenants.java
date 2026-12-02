package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Port des compétences reconnues aux intervenants (ADR-0040), toujours lues dans l'établissement du contexte. */
public interface DepotCompetencesDesIntervenants {

    /** Les compétences d'un intervenant, dans l'ordre où elles lui ont été reconnues. */
    List<CompetenceDIntervenant> de(ContexteAutorisation contexte, String intervenant);

    /** Les compétences de chacun de ces intervenants, lues en une fois; un intervenant sans compétence a un ensemble vide. */
    Map<String, Set<IdentifiantValeur>> deChacun(ContexteAutorisation contexte, Collection<String> intervenants);

    /**
     * Les compétences reconnues de chacun de ces intervenants, avec leur date de validité (US-582) : le contrôle
     * d'assignation les juge au jour de chaque occurrence. Un intervenant sans compétence a une liste vide. Par
     * défaut, une lecture par intervenant; un adaptateur peut tout lire en une fois.
     */
    default Map<String, List<CompetenceDIntervenant>> reconnuesDeChacun(ContexteAutorisation contexte,
                                                                       Collection<String> intervenants) {
        Map<String, List<CompetenceDIntervenant>> resultat = new TreeMap<>();
        intervenants.forEach(intervenant -> resultat.put(intervenant, List.copyOf(de(contexte, intervenant))));
        return resultat;
    }

    /**
     * Les compétences de l'établissement dont la date de validité tombe au plus tard ce jour-là, échues comprises
     * (US-582, relevé des échéances); jamais celles qui n'ont pas d'échéance.
     */
    List<CompetenceDIntervenant> echeantAuPlusTard(ContexteAutorisation contexte, LocalDate limite);

    /** Reconnaît la compétence; si elle l'est déjà, en renouvelle la date de validité (US-582). */
    void attribuer(CompetenceDIntervenant competence);

    /** Retire la compétence; faux si l'intervenant ne la détenait pas. */
    boolean retirer(ContexteAutorisation contexte, String intervenant, IdentifiantValeur competence);
}
