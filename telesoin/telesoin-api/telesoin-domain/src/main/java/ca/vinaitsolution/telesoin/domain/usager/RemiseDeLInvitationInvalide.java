package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une combinaison de canaux de remise que la règle des deux canaux refuse (US-644, ADR-0244). */
public final class RemiseDeLInvitationInvalide extends RegleMetierViolee {

    private RemiseDeLInvitationInvalide(String cle, String gabarit) {
        super(cle, gabarit);
    }

    static RemiseDeLInvitationInvalide canauxObligatoires() {
        return new RemiseDeLInvitationInvalide("refus.domaine.usager.remise-canaux-obligatoires",
                "Choisissez comment remettre le lien d'activation et le code de remise.");
    }

    static RemiseDeLInvitationInvalide codeJamaisParCourriel() {
        return new RemiseDeLInvitationInvalide("refus.domaine.usager.remise-code-jamais-par-courriel",
                "Le code de remise ne part jamais par courriel : remettez-le en personne, par lettre ou par texto.");
    }

    static RemiseDeLInvitationInvalide codeEtLienSurLeMemeCanal() {
        return new RemiseDeLInvitationInvalide("refus.domaine.usager.remise-code-et-lien-sur-deux-canaux",
                "Le lien envoyé à distance et le code de remise doivent voyager par deux canaux différents.");
    }

    static RemiseDeLInvitationInvalide remiseEnMainPropreEmporteLeCode() {
        return new RemiseDeLInvitationInvalide("refus.domaine.usager.remise-en-main-propre-emporte-le-code",
                "Un lien remis en main propre emporte son code par la même remise : lettre ou écran, pas les deux.");
    }
}
