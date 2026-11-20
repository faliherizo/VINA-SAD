package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Ce que les rôles connus d'un <em>autre</em> intervenant lui permettent (critère 5.3, ADR-0040) : la
 * planification refuse ou signale l'assignation de quelqu'un qui n'a pas la permission de réaliser
 * l'intervention.
 *
 * <p>Seuls comptent les rôles que la plateforme connaît sans la personne : ceux de son compte local et les
 * rôles personnalisés qui lui sont attribués. Les rôles d'un compte fédéré n'arrivent qu'avec son jeton, à
 * sa connexion : ils sont inconnus ici, et la permission y est réputée absente.
 */
public interface PermissionsDesIntervenants {

    boolean detient(ContexteAutorisation contexte, String intervenant, String permission);
}
