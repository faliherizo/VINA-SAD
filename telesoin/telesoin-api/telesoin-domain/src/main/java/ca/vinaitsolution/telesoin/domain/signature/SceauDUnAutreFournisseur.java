package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Un sceau ne se vérifie qu'auprès du fournisseur qui l'a apposé (ADR-0093). */
public class SceauDUnAutreFournisseur extends RegleMetierViolee {

    public SceauDUnAutreFournisseur(SceauElectronique sceau, String fournisseur) {
        super("refus.domaine.signature.sceau-d-un-autre-fournisseur",
                "Ce sceau a été apposé par « {{apposePar}} » : « {{fournisseur}} » ne peut pas le vérifier.",
                ParametreDeRefus.texte("apposePar", String.valueOf(sceau.fournisseur())),
                ParametreDeRefus.texte("fournisseur", fournisseur));
    }
}
