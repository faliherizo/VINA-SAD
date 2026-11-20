package ca.vinaitsolution.telesoin.infrastructure.debit;

import ca.vinaitsolution.telesoin.domain.debit.Quota;

/**
 * Quotas de la plateforme (Devis 19.2, ADR-0049).
 *
 * <p>Un client authentifié est compté par son compte, quelle que soit l'adresse d'où il appelle; un
 * client anonyme, par son adresse. Deux quotas distincts : derrière la traduction d'adresses d'un
 * établissement, des centaines de personnes partagent une adresse, et le quota anonyme ne doit pas
 * plafonner, à lui seul, les requêtes des personnes déjà connectées.
 */
public record ReglesDeQuota(Quota parCompte, Quota parAdresse) {
}
