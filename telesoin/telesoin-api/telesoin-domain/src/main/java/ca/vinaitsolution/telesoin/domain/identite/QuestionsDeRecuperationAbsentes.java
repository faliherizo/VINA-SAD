package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le titulaire n'a rédigé aucune question de récupération (US-645) : la vérification par questions est impossible,
 * seule reste la vérification en personne.
 */
public class QuestionsDeRecuperationAbsentes extends RegleMetierViolee {

    public QuestionsDeRecuperationAbsentes() {
        super("refus.domaine.identite.questions-de-recuperation-absentes",
                "Ce compte n'a aucune question de récupération : vérifiez l'identité en personne.");
    }
}
