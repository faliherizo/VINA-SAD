package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;

/**
 * Le fournisseur qui scelle les actes et le manifeste d'export (US-636, ADR-0242) : celui que l'établissement a
 * retenu en paramètre; « plateforme » s'en remet à la configuration de l'environnement (ADR-0093).
 */
public final class ChoixDuFournisseurParParametre implements ChoixDuFournisseurDeSignature {

    private final VoiesDeSignatureRetenues voies;
    private final ChoixDuFournisseurDeSignature selonLaPlateforme;

    public ChoixDuFournisseurParParametre(VoiesDeSignatureRetenues voies,
                                          ChoixDuFournisseurDeSignature selonLaPlateforme) {
        this.voies = voies;
        this.selonLaPlateforme = selonLaPlateforme;
    }

    @Override
    public String fournisseurDe(IdentifiantEtablissement etablissement) {
        VoieDeSignature voie = voies.retenue(etablissement, UsageDeSignature.SCEAU);
        return voie.estSelonLaPlateforme() ? selonLaPlateforme.fournisseurDe(etablissement) : voie.code();
    }
}
