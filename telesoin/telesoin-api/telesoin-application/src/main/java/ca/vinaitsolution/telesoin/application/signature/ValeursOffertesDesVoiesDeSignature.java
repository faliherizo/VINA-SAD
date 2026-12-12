package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.plateforme.ValeursOffertes;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.signature.OffreDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;
import java.util.List;
import java.util.Optional;

/**
 * Les voies de signature que l'écran des paramètres propose et accepte (US-636, ADR-0242) : celles que cette
 * plateforme offre — VinaSign seulement s'il y est configuré. Les autres paramètres gardent tous leurs choix.
 */
public final class ValeursOffertesDesVoiesDeSignature implements ValeursOffertes {

    private final OffreDesVoiesDeSignature offre;

    public ValeursOffertesDesVoiesDeSignature(OffreDesVoiesDeSignature offre) {
        this.offre = offre;
    }

    @Override
    public List<String> parmi(CleDeModule module, ChampDeConfiguration champ) {
        Optional<UsageDeSignature> usage = usage(module, champ);
        if (usage.isEmpty()) {
            return champ.choix();
        }
        return champ.choix().stream().filter(code -> offre.estOfferte(usage.get(), new VoieDeSignature(code)))
                .toList();
    }

    private static Optional<UsageDeSignature> usage(CleDeModule module, ChampDeConfiguration champ) {
        return VoiesDeSignatureParParametre.MODULE.equals(module.valeur())
                ? UsageDeSignature.duParametre(champ.cle()) : Optional.empty();
    }
}
