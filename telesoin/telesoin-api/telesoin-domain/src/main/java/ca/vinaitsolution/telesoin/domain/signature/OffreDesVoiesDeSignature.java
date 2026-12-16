package ca.vinaitsolution.telesoin.domain.signature;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Les voies de signature que cette plateforme offre, pour chaque usage (US-636, ADR-0242) : « plateforme » et
 * « interne » toujours, un fournisseur tiers seulement s'il est configuré. C'est ce qui borne le paramètre de
 * l'établissement, à la saisie comme à l'usage.
 */
public final class OffreDesVoiesDeSignature {

    private final Map<UsageDeSignature, Set<VoieDeSignature>> parUsage;

    private OffreDesVoiesDeSignature(Map<UsageDeSignature, Set<VoieDeSignature>> parUsage) {
        this.parUsage = parUsage;
    }

    /**
     * @param tiers les fournisseurs configurés, par usage; un usage absent n'offre que les voies de base
     */
    public static OffreDesVoiesDeSignature de(Map<UsageDeSignature, Set<String>> tiers) {
        Map<UsageDeSignature, Set<VoieDeSignature>> parUsage = new EnumMap<>(UsageDeSignature.class);
        for (UsageDeSignature usage : UsageDeSignature.values()) {
            Set<VoieDeSignature> voies = new LinkedHashSet<>(List.of(VoieDeSignature.SELON_LA_PLATEFORME,
                    VoieDeSignature.INTERNE));
            tiers.getOrDefault(usage, Set.of()).stream().sorted().map(VoieDeSignature::new).forEach(voies::add);
            parUsage.put(usage, Set.copyOf(voies));
        }
        return new OffreDesVoiesDeSignature(parUsage);
    }

    public boolean estOfferte(UsageDeSignature usage, VoieDeSignature voie) {
        return parUsage.get(usage).contains(voie);
    }

    /** Vrai si un fournisseur tiers est configuré pour cet usage. */
    public boolean aUnTiers(UsageDeSignature usage) {
        return parUsage.get(usage).stream().anyMatch(voie -> !voie.estSelonLaPlateforme() && !voie.estInterne());
    }

    /** La voie, si elle est offerte pour cet usage; le refus qui dit quoi corriger sinon. */
    public VoieDeSignature exigerOfferte(UsageDeSignature usage, VoieDeSignature voie) {
        if (!estOfferte(usage, voie)) {
            throw new VoieDeSignatureNonOfferte(usage, voie);
        }
        return voie;
    }
}
