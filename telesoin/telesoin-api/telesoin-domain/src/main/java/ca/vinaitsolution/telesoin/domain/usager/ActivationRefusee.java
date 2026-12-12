package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;

/**
 * Refus indifférencié de l'activation d'une invitation au portail (US-643, ADR-0244) : lien inconnu, échu, révoqué ou
 * déjà utilisé, code de remise ou date de naissance faux reçoivent tous ce même refus, sans quoi la réponse dirait
 * lequel des trois est juste. Il dit quoi vérifier, jamais ce qui a échoué.
 */
public class ActivationRefusee extends AccesRefuse {

    public ActivationRefusee() {
        super("refus.domaine.usager.activation-refusee",
                "Activation impossible. Vérifiez que vous avez ouvert le lien le plus récent, puis le code de remise "
                        + "et votre date de naissance. Après cinq essais, ou si le lien a expiré, demandez une "
                        + "nouvelle invitation à votre équipe de soins.");
    }
}
