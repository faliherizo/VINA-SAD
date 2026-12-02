package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Une ligne du relevé des échéances (US-582, ADR-0185) : la compétence reconnue, son état, et les jours qui la
 * séparent de sa date de validité — négatifs si elle est échue.
 */
public record EcheanceDeCompetence(CompetenceDIntervenant competence, EtatDEcheance etat, long jours) {
}
