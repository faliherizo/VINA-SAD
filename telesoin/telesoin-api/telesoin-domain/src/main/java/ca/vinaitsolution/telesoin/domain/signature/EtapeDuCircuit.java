package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une étape du circuit de signature d'un document (addenda 1 Q18 et Q25, ADR-0173) : son rang dans l'ordre du
 * circuit, sa nature (cosignature ou approbation), le groupe à qui elle est confiée et le nombre de signatures
 * distinctes qu'elle attend de ce groupe. Elle ne s'ouvre que lorsque l'étape précédente est complète.
 *
 * @param rang               place dans le circuit, à partir de 1 (la signature de l'auteur précède, au rang 0)
 * @param signaturesRequises personnes distinctes du groupe qui doivent signer, de 1 à {@value #AU_PLUS}
 */
public record EtapeDuCircuit(int rang, Etape nature, GroupeDeSignataires groupe, int signaturesRequises) {

    /** Au plus autant de signatures par étape : au-delà, c'est une liste de diffusion, non un circuit. */
    public static final int AU_PLUS = 10;

    public EtapeDuCircuit {
        if (nature == null || nature == Etape.SIGNATURE || groupe == null) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.etape-incomplete",
                    "Une étape du circuit est une cosignature ou une approbation, confiée à un groupe.");
        }
        if (rang < 1) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.rang-invalide",
                    "Les étapes du circuit se numérotent à partir de 1.");
        }
        if (signaturesRequises < 1 || signaturesRequises > AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.nombre-de-signatures",
                    "Une étape attend de 1 à {{maximum}} signatures.", ParametreDeRefus.nombre("maximum", AU_PLUS));
        }
    }
}
