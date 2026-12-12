package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;
import java.util.Optional;

/**
 * La signature de l'usager sur place (US-636, ADR-0242) : « interne » le fait signer sur l'appareil (ADR-0103), un
 * fournisseur la recueille chez lui, « plateforme » s'en remet à la configuration (ADR-0209).
 */
public final class ChoixDeLaSignatureSurPlaceParParametre implements ChoixDeLaSignatureSurPlace {

    private final VoiesDeSignatureRetenues voies;
    private final ChoixDeLaSignatureSurPlace selonLaPlateforme;

    public ChoixDeLaSignatureSurPlaceParParametre(VoiesDeSignatureRetenues voies,
                                                  ChoixDeLaSignatureSurPlace selonLaPlateforme) {
        this.voies = voies;
        this.selonLaPlateforme = selonLaPlateforme;
    }

    @Override
    public Optional<String> fournisseurDe(IdentifiantEtablissement etablissement) {
        VoieDeSignature voie = voies.retenue(etablissement, UsageDeSignature.SUR_PLACE);
        if (voie.estSelonLaPlateforme()) {
            return selonLaPlateforme.fournisseurDe(etablissement);
        }
        return voie.estInterne() ? Optional.empty() : Optional.of(voie.code());
    }
}
