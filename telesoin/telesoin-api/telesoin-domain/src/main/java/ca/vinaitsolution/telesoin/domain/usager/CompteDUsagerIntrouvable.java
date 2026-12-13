package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;

/** L'usager n'a aucun compte au portail dans l'établissement (US-645) : rien à réinitialiser. */
public class CompteDUsagerIntrouvable extends RessourceIntrouvable {

    public CompteDUsagerIntrouvable() {
        super("refus.domaine.usager.compte-d-usager-introuvable", "L'usager n'a aucun compte au portail.");
    }
}
