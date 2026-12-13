package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * L'identité du titulaire n'est pas vérifiée (US-645) : pièce non attestée, réponses fausses ou absentes. Le second
 * facteur reste tel quel; une réponse fausse compte contre les questions, que trop d'essais verrouillent.
 */
public class IdentiteNonVerifiee extends RegleMetierViolee {

    public IdentiteNonVerifiee() {
        super("refus.domaine.identite.identite-non-verifiee",
                "Identité non vérifiée : attestez la pièce examinée en personne, ou faites répondre juste à toutes les "
                        + "questions de récupération.");
    }
}
