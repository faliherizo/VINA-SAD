package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le nom du représentant, tel que l'équipe le connaît, est obligatoire et borné (US-646).
 */
public class NomDuRepresentantInvalide extends RegleMetierViolee {

    public NomDuRepresentantInvalide() {
        super("refus.domaine.usager.nom-du-representant-invalide",
                "Le nom du représentant est obligatoire et ne dépasse pas 128 caractères.");
    }
}
