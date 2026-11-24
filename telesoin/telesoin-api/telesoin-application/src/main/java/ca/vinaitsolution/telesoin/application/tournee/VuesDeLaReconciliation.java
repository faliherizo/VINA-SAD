package ca.vinaitsolution.telesoin.application.tournee;

import java.time.Instant;
import java.util.List;

/**
 * Ce que l'écran de réconciliation reçoit (critère 6.9, ADR-0084) : la saisie de l'intervenant et l'état de la
 * visite au serveur, chacun en champs nommés, côte à côte. Un champ sans objet est {@code null}.
 */
public final class VuesDeLaReconciliation {

    private VuesDeLaReconciliation() {
    }

    /**
     * Le conflit, les deux côtés, et la décision s'il y en a une.
     *
     * @param versionActuelle version du service au moment de la lecture : l'écran la renvoie pour appliquer, et
     *                        le serveur refuse si elle a changé entre-temps
     * @param rejouable       faux pour une saisie reçue avant qu'elle soit gardée sous une forme rejouable : elle
     *                        ne peut qu'être écartée
     * @param tacheAchevee    après une décision, vrai si la tâche de réconciliation est achevée; {@code null} à la
     *                        lecture
     */
    public record VueReconciliation(String tache, String occurrence, String usager, String intervenant,
                                    String nature, String libelleNature, Instant saisieA, Instant recueA,
                                    String motifDuConflit, List<VueChamp> saisie, List<VueChamp> serveur,
                                    int versionAttendue, int versionActuelle, boolean rejouable,
                                    VueDecision decision, Boolean tacheAchevee) {
    }

    /** Un champ nommé et sa valeur, en mots. */
    public record VueChamp(String libelle, String valeur) {
    }

    /** La décision prise : appliquée (sous quelle version) ou écartée (pour quel motif), par qui, quand. */
    public record VueDecision(String sens, Integer versionDuService, String motif, String par, Instant le) {
    }
}
