package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.signature.OffreDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * Les voies de signature lues dans les paramètres de l'établissement en vigueur au jour de son calendrier (US-636,
 * DYN-05, ADR-0242), un paramètre par usage, déclaré par le module socle « plateforme » : le sceau des actes et du
 * manifeste d'export, la signature personnelle, la signature sur place servent tout établissement, quels que soient
 * ses modules.
 *
 * <p>Une voie en vigueur que la plateforme n'offre plus (VinaSign retiré de la configuration après coup) est refusée
 * : rien ne se signe en silence par une autre voie que celle que l'établissement a choisie.
 */
public final class VoiesDeSignatureParParametre implements VoiesDeSignatureRetenues {

    /** Le module socle qui déclare les paramètres. */
    public static final String MODULE = "plateforme";

    private final ParametresDEtablissement parametres;
    private final OffreDesVoiesDeSignature offre;

    public VoiesDeSignatureParParametre(ParametresDEtablissement parametres, OffreDesVoiesDeSignature offre) {
        this.parametres = parametres;
        this.offre = offre;
    }

    @Override
    public VoieDeSignature retenue(IdentifiantEtablissement etablissement, UsageDeSignature usage) {
        VoieDeSignature voie = parametres.enVigueur(etablissement, MODULE).valeur(usage.parametre())
                .map(VoieDeSignature::new).orElse(VoieDeSignature.SELON_LA_PLATEFORME);
        return offre.exigerOfferte(usage, voie);
    }

    /**
     * Les paramètres à déclarer, un par usage : « plateforme » par défaut — rien ne change pour un établissement qui
     * n'a rien fixé —, « interne », et chaque fournisseur tiers que le produit connaît. Ce qui est offert sur une
     * plateforme donnée se restreint à l'exécution ({@link ValeursOffertesDesVoiesDeSignature}).
     */
    public static List<ChampDeConfiguration> champs(String... fournisseursTiers) {
        String[] choix = Stream.concat(Stream.of(VoieDeSignature.SELON_LA_PLATEFORME.code(),
                VoieDeSignature.INTERNE.code()), Arrays.stream(fournisseursTiers)).toArray(String[]::new);
        return Arrays.stream(UsageDeSignature.values()).map(usage -> ChampDeConfiguration.choix(usage.parametre(),
                VoieDeSignature.SELON_LA_PLATEFORME.code(), choix)).toList();
    }
}
