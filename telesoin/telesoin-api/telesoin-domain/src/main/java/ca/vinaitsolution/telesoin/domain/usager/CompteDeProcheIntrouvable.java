package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le compte à lier n'est pas un compte de proche aidant actif de l'établissement (US-642) : la liaison ne vise jamais
 * un compte d'un autre établissement, ni un compte du personnel.
 */
public class CompteDeProcheIntrouvable extends RegleMetierViolee {

    public CompteDeProcheIntrouvable() {
        super("refus.domaine.usager.compte-de-proche-introuvable",
                "Aucun compte de proche aidant actif ne porte cet identifiant dans votre établissement : choisissez "
                        + "un proche proposé, ou invitez-le.");
    }
}
