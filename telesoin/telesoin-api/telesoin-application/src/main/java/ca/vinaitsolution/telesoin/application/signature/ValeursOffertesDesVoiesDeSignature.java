package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.plateforme.ValeursOffertes;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.ExigenceDHorodatage;
import ca.vinaitsolution.telesoin.domain.signature.OffreDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;
import java.util.List;
import java.util.Optional;

/**
 * Les voies de signature que l'écran des paramètres propose et accepte (US-636, ADR-0242) : celles que cette
 * plateforme offre — VinaSign seulement s'il y est configuré. L'horodatage ne s'y exige que si un fournisseur tiers peut
 * le donner (US-653, ADR-0273). Les autres paramètres gardent tous leurs choix.
 */
public final class ValeursOffertesDesVoiesDeSignature implements ValeursOffertes {

    private final OffreDesVoiesDeSignature offre;

    public ValeursOffertesDesVoiesDeSignature(OffreDesVoiesDeSignature offre) {
        this.offre = offre;
    }

    @Override
    public List<String> parmi(CleDeModule module, ChampDeConfiguration champ) {
        if (regleLHorodatage(module, champ) && !offre.aUnTiers(UsageDeSignature.SCEAU)) {
            return champ.choix().stream().filter(code -> !ExigenceDHorodatage.de(code).estObligatoire()).toList();
        }
        Optional<UsageDeSignature> usage = usage(module, champ);
        if (usage.isEmpty()) {
            return champ.choix();
        }
        return champ.choix().stream().filter(code -> offre.estOfferte(usage.get(), new VoieDeSignature(code)))
                .toList();
    }

    private static boolean regleLHorodatage(CleDeModule module, ChampDeConfiguration champ) {
        return VoiesDeSignatureParParametre.MODULE.equals(module.valeur())
                && DocumentAHorodater.duParametre(champ.cle()).isPresent();
    }

    private static Optional<UsageDeSignature> usage(CleDeModule module, ChampDeConfiguration champ) {
        return VoiesDeSignatureParParametre.MODULE.equals(module.valeur())
                ? UsageDeSignature.duParametre(champ.cle()) : Optional.empty();
    }
}
