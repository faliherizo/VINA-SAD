package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.domain.sante.HistoriqueDesAdministrations;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import java.time.Instant;
import java.util.List;

/**
 * La médication en SAD d'un usager, telle que l'écran la montre (addenda 1, Q40; ADR-0176) : les médicaments du profil
 * qu'on administre, les choix de l'établissement, les administrations consignées et le suivi infirmier — corrigés
 * compris, chacun marqué.
 *
 * @param medicaments     les lignes du profil médicamenteux, actives d'abord
 * @param voies           les voies d'administration actives de l'établissement
 * @param adhesions       les adhésions actives de l'établissement, chacune dite écart ou non
 * @param administrations les administrations, la plus récente d'abord
 * @param observations    le suivi infirmier, la plus récente observation d'abord
 */
public record VueDuSuiviDeLaMedication(String usager, List<VueMedicament> medicaments, List<VueChoix> voies,
                                       List<VueAdhesion> adhesions, List<VueAdministration> administrations,
                                       List<VueObservation> observations) {

    /** Un médicament du profil, tel qu'on le choisit pour l'administrer. */
    public record VueMedicament(String identifiant, String denomination, String posologie, VueChoix voie,
                                boolean actif) {
    }

    /** Une adhésion de la liste de l'établissement, et si elle appelle une intervention. */
    public record VueAdhesion(String id, String code, String libelle, boolean estUnEcart) {
    }

    /**
     * Une administration consignée.
     *
     * @param realise     la prise prévue qu'elle documente
     * @param realiseePar l'administration qui documente cette prise prévue
     * @param corrige     l'administration qu'elle corrige, par addendum
     * @param corrigeePar l'addendum qui la corrige
     */
    public record VueAdministration(String identifiant, String medicament, String denomination,
                                    IssueDAdministration issue, HistoriqueDesAdministrations.Etat etat,
                                    Instant prevueA, Instant administreeA, String dose, VueChoix voie, String motif,
                                    String realise, String realiseePar, String corrige, String motifDeCorrection,
                                    String corrigeePar, String consigneePar, Instant consigneeA) {
    }

    /**
     * Une observation du suivi infirmier de la médication.
     *
     * @param ecart       vrai si l'adhésion est un écart, ou si un effet ou une réaction est observé
     * @param allergie    l'allergie du volet allergique où la réaction a été versée
     * @param tache       la tâche ouverte pour assurer la suite
     * @param corrige     l'observation qu'elle corrige, par addendum
     * @param corrigeePar l'addendum qui la corrige
     */
    public record VueObservation(String identifiant, String medicament, String denomination, Instant observeeA,
                                 VueChoix adhesion, boolean ecart, String effetsSecondaires, String reaction,
                                 String intervention, String allergie, String tache, String corrige,
                                 String motifDeCorrection, String corrigeePar, String consigneePar,
                                 Instant consigneeA) {
    }
}
