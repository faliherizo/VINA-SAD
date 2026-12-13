package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;

/** La demande d'accès n'existe pas dans l'établissement (US-650) : celle d'un autre établissement non plus. */
public class DemandeDAccesIntrouvable extends RessourceIntrouvable {

    public DemandeDAccesIntrouvable() {
        super("refus.domaine.usager.demande-d-acces-introuvable", "Demande d'accès introuvable.");
    }
}
