package ca.vinaitsolution.telesoin.application.plateforme;

import java.util.Optional;

/**
 * Traduit une clé de libellé (RG-103-6).
 *
 * <p>Les modules ne portent que des clés; le texte vit dans les ressources de traduction, pour
 * qu'ajouter une langue ne demande aucune modification du code des modules.
 */
public interface TraductionDesLibelles {

    /** Libellé de la clé, ou vide si aucune traduction n'existe. */
    Optional<String> traduire(String cle);
}
