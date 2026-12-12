package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Aucune finalité active de l'établissement ne gouverne le portail (US-642, critère 16.18, ADR-0028) : le consentement
 * « portail » ne peut pas être accordé, donc l'invitation ne s'émet pas.
 */
public class FinalitePortailAbsente extends RegleMetierViolee {

    public FinalitePortailAbsente() {
        super("refus.domaine.usager.finalite-portail-absente",
                "Votre établissement n'a défini aucune finalité de consentement qui encadre l'usage du portail : "
                        + "définissez-la, puis recueillez le consentement de l'usager.");
    }
}
