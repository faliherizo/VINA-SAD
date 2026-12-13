package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.EffetDeLaFusionSurLesComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;

/**
 * Ce qu'une fusion de dossiers entraîne pour les accès de la personne (critère 19.7, US-647, ADR-0244) : ses comptes
 * d'usager et les consentements donnés à ses proches. La file des doublons l'appelle une fois la décision
 * enregistrée, dans la même transaction.
 */
public interface ConsequencesDeLaFusion {

    /**
     * L'effet d'une fusion sur les accès, tel que la file des doublons le montre.
     *
     * @param comptes               l'effet sur les comptes d'usager
     * @param consentementsReportes le nombre de consentements à des tiers reportés au dossier conservé
     * @param courrielsRemis        le nombre d'avis partis par courriel aux comptes suspendus, au geste seulement
     */
    record Effet(EffetDeLaFusionSurLesComptes comptes, int consentementsReportes, int courrielsRemis) {

        public static final Effet AUCUN = new Effet(EffetDeLaFusionSurLesComptes.AUCUN, 0, 0);
    }

    /** Applique la fusion que ce doublon vient de décider. */
    Effet fusionner(ContexteAutorisation contexte, DoublonDUsagers fusionne);

    /** Rétablit l'état d'avant la fusion que ce doublon vient d'annuler. Idempotente. */
    Effet annuler(ContexteAutorisation contexte, DoublonDUsagers annule);

    /** L'effet que ce doublon a eu, pour la file : aucun s'il n'a jamais été fusionné. */
    Effet constatee(ContexteAutorisation contexte, DoublonDUsagers doublon);
}
