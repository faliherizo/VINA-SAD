package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.util.Optional;

/**
 * Traduit une clé de libellé (RG-103-6).
 *
 * <p>Les modules ne portent que des clés; le texte vit dans les ressources de traduction, pour
 * qu'ajouter une langue ne demande aucune modification du code des modules.
 */
@FunctionalInterface
public interface TraductionDesLibelles {

    /** Libellé de la clé en français, langue de la plateforme, ou vide si aucune traduction n'existe. */
    Optional<String> traduire(String cle);

    /**
     * Libellé de la clé <strong>rédigé</strong> dans cette langue (critère 1.2, ADR-0122), ou vide s'il ne l'est pas :
     * l'appelant décide alors du repli, et peut annoncer la langue de ce qu'il montre. Sans autre langue livrée, seul
     * le français répond.
     */
    default Optional<String> traduire(String cle, LangueDeLibelle langue) {
        return LangueDeLibelle.FRANCAIS.equals(langue) ? traduire(cle) : Optional.empty();
    }
}
