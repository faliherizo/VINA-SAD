package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * La qualité d'un signataire sur place (ADR-0209) : un code du référentiel {@code qualite-signataire} du fournisseur
 * (VS-ADR-010 de VinaSign). Le représentant légal signe au nom d'une personne qu'il nomme.
 */
public record QualiteSurPlace(String code) {

    private static final Pattern CODE = Pattern.compile("[a-z][a-z0-9-]{1,39}");

    /** L'usager signe lui-même. */
    public static final QualiteSurPlace USAGER = new QualiteSurPlace("usager");
    /** Le représentant légal signe au nom de l'usager. */
    public static final QualiteSurPlace REPRESENTANT_LEGAL = new QualiteSurPlace("representant-legal");

    public QualiteSurPlace {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.qualite-invalide",
                    "Qualité du signataire invalide (code du référentiel du fournisseur attendu).");
        }
    }

    /** Vrai si le signataire agit au nom d'une autre personne, qu'il doit alors nommer. */
    public boolean representeQuelquUn() {
        return REPRESENTANT_LEGAL.equals(this);
    }
}
