package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;

/**
 * Cette identité citoyenne ouvre déjà un compte de l'établissement, ou ce compte est déjà lié à une autre (US-649,
 * ADR-0264) : une identité, un compte par établissement. L'invitation reste active, pour une activation par mot de
 * passe.
 */
public class IdentiteNumeriqueDejaLiee extends AccesRefuse {

    public IdentiteNumeriqueDejaLiee() {
        super("refus.domaine.identite.identite-numerique-deja-liee",
                "Cette identité numérique est déjà liée à un compte de l'établissement, ou ce compte à une autre "
                + "identité. Connectez-vous avec l'identité numérique, ou activez ce compte par mot de passe.");
    }
}
