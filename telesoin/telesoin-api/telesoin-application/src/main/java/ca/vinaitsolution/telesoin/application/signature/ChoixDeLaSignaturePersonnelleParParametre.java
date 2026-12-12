package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;
import java.util.Optional;

/**
 * La signature personnelle des documents (US-636, ADR-0242) : « interne » la retire — les actes se scellent comme
 * avant (ADR-0093) —, un fournisseur l'exige chez lui, « plateforme » s'en remet à la configuration (ADR-0126).
 */
public final class ChoixDeLaSignaturePersonnelleParParametre implements ChoixDeLaSignaturePersonnelle {

    private final VoiesDeSignatureRetenues voies;
    private final ChoixDeLaSignaturePersonnelle selonLaPlateforme;
    private final ReglagesDeSignaturePersonnelle reglages;

    public ChoixDeLaSignaturePersonnelleParParametre(VoiesDeSignatureRetenues voies,
                                                     ChoixDeLaSignaturePersonnelle selonLaPlateforme,
                                                     ReglagesDeSignaturePersonnelle reglages) {
        this.voies = voies;
        this.selonLaPlateforme = selonLaPlateforme;
        this.reglages = reglages;
    }

    @Override
    public Optional<ReglageDeSignaturePersonnelle> pour(IdentifiantEtablissement etablissement) {
        VoieDeSignature voie = voies.retenue(etablissement, UsageDeSignature.PERSONNELLE);
        if (voie.estSelonLaPlateforme()) {
            return selonLaPlateforme.pour(etablissement);
        }
        return voie.estInterne() ? Optional.empty() : Optional.of(reglages.chez(etablissement, voie.code()));
    }
}
