package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;

/**
 * Port : le titre d'accès au dossier d'un usager, portée d'équipe comprise (FONC-T01, ADR-0007).
 *
 * <p>Il existe pour les modules qui touchent le dossier d'un usager sans requérir la
 * télésurveillance — l'éducation, qui ne requiert que le module usager — ou qui n'ont pas à connaître
 * l'épisode : la saisie d'une mesure et la demande d'une synthèse. L'équipe responsable d'un
 * usager se lit sur son épisode de suivi, que ces modules ne peuvent pas connaître; ils dépendent
 * donc de cette décision, et la télésurveillance la leur fournit. Sans épisode lisible, l'usager
 * reste fermé au rôle d'équipe : refus par défaut.
 */
public interface PorteeDAccesAuDossier {

    /**
     * Exige le titre d'accès au dossier ({@link AccesAuDossier}); tenu d'un rôle limité à l'équipe,
     * il ne vaut que sur les usagers de ses équipes.
     */
    void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager, AccesAuDossier.Action action);

    /** Refuse un geste décidé par cette permission sur un usager qu'aucune de ses équipes ne suit. */
    void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager);

    /**
     * Côté écriture (C-2026-006, ADR-0155) : la même portée, plus la preuve que l'usager est inscrit
     * dans l'établissement de la session. Une écriture qui rattache une ligne à un usager lit l'usager
     * et l'établissement sur la preuve rendue; sans elle, elle n'a rien à écrire.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.UsagerHorsDeLEtablissement si l'usager n'y est
     *         pas inscrit — un 404, qui ne dit pas s'il existe ailleurs
     */
    UsagerInscrit exigerLEcriture(ContexteAutorisation contexte, String permission, IdentifiantUsager usager);
}
