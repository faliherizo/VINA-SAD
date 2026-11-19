package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Map;
import java.util.UUID;

/**
 * Ce que les plans d'intervention lisent de la liste des problèmes du dossier de santé : l'identifiant et
 * le libellé de chaque problème de l'usager, quel que soit son statut — un plan peut viser un problème
 * résolu depuis.
 *
 * <p>Port propre aux plans, implanté dans le contexte « santé » : aucun agrégat du dossier de santé ne
 * circule hors de son contexte (AD-36), seuls un identifiant et un texte.
 */
@FunctionalInterface
public interface ProblemesDuDossier {

    /** Libellé de chaque problème du dossier de l'usager, par identifiant. */
    Map<UUID, String> libelles(ContexteAutorisation contexte, IdentifiantUsager usager);
}
