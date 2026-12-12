package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La voie de signature retenue par l'établissement n'est pas offerte sur cette plateforme (US-636, ADR-0242) : sa
 * configuration a changé depuis que le paramètre a été fixé. Rien ne se signe alors par une autre voie — un sceau
 * interne là où l'établissement a exigé VinaSign n'aurait pas la valeur qu'il a choisie : on refuse, et on dit quoi
 * corriger.
 */
public class VoieDeSignatureNonOfferte extends RegleMetierViolee {

    public VoieDeSignatureNonOfferte(UsageDeSignature usage, VoieDeSignature voie) {
        super("refus.domaine.signature.voie-non-offerte",
                "La voie de signature « {{voie}} » que votre établissement a retenue n'est pas configurée sur cette "
                        + "plateforme : rien n'est signé par une autre voie. Choisissez une voie offerte au paramètre "
                        + "« {{parametre}} », ou faites configurer ce fournisseur.",
                ParametreDeRefus.texte("voie", voie.code()), ParametreDeRefus.texte("parametre", usage.parametre()));
    }
}
