package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Un sceau ne se vérifie qu'auprès du fournisseur qui l'a apposé (ADR-0093). */
public class SceauDUnAutreFournisseur extends RegleMetierViolee {

    public SceauDUnAutreFournisseur(SceauElectronique sceau, String fournisseur) {
        super("Ce sceau a été apposé par « %s » : « %s » ne peut pas le vérifier.".formatted(sceau.fournisseur(),
                fournisseur));
    }
}
