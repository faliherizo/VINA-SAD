package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une ligne du détail d'un relevé (US-630, ADR-0250) : un usager facturable, sous son pseudonyme, et son type. C'est
 * ce que l'établissement contrôle; l'exploitation de la plateforme ne la reçoit jamais.
 */
public record LigneDuReleve(UsagerPseudonymise pseudonyme, TypeDeSuivi type, boolean basculeEnLongTerme) {

    public LigneDuReleve {
        if (pseudonyme == null || type == null || basculeEnLongTerme && type != TypeDeSuivi.LONG_TERME) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.ligne-du-releve-complete",
                    "Une ligne du relevé porte son pseudonyme et son type; une bascule est long terme.");
        }
    }

    /** L'écriture canonique de la ligne, dans l'empreinte du relevé. */
    String canonique() {
        return pseudonyme + ";" + type + ";" + basculeEnLongTerme;
    }
}
