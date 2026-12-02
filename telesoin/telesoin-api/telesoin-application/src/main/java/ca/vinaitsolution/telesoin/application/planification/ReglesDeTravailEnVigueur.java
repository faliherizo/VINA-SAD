package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.planification.ReglesDeTravail;

/**
 * Les règles de travail qui valent pour une occurrence (US-583, ADR-0185) : celles du lieu de son équipe responsable
 * — unité, puis territoire, puis établissement.
 */
@FunctionalInterface
public interface ReglesDeTravailEnVigueur {

    ReglesDeTravail pour(ContexteAutorisation contexte, IdentifiantEquipe equipe);

    /** Aucune règle, nulle part : le contrôle ne fait rien. */
    static ReglesDeTravailEnVigueur aucune() {
        return (contexte, equipe) -> ReglesDeTravail.aucune();
    }
}
