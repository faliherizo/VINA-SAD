package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La demande vient d'un usager qui a déjà son compte, et l'établissement n'a pas ouvert la réémission en libre-service
 * (US-645) : la concordance automatique ne l'accepte pas, la demande attend une intervenante.
 */
public class ReemissionEnLibreServiceDesactivee extends RegleMetierViolee {

    public ReemissionEnLibreServiceDesactivee() {
        super("refus.application.usager.reemission-en-libre-service-desactivee",
                "La réémission en libre-service est désactivée : une intervenante traitera la demande.");
    }
}
