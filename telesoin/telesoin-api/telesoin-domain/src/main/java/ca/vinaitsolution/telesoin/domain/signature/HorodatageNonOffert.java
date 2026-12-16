package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * L'établissement exige l'horodatage de ce document, et la plateforme n'a aucune autorité d'horodatage (US-653,
 * ADR-0273). Rien ne se signe alors sans jeton : on refuse, et on dit quoi corriger.
 */
public class HorodatageNonOffert extends RegleMetierViolee {

    public HorodatageNonOffert(DocumentAHorodater document) {
        super("refus.domaine.signature.horodatage-non-offert",
                "Votre établissement exige l'horodatage de ce document, et aucune autorité d'horodatage n'est configurée "
                        + "sur cette plateforme : rien n'est signé. Changez le paramètre « {{parametre}} », ou faites "
                        + "configurer l'horodatage.",
                ParametreDeRefus.texte("parametre", document.parametre()));
    }
}
