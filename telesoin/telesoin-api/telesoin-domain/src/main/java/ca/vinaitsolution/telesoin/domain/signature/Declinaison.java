package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * La déclinaison d'un type de document à laquelle une règle de signature s'applique (addenda 1 Q18, ADR-0173) :
 * pour une version de plan, le type de plan (PI, PSI, PTI…), désigné par l'identifiant de sa valeur au référentiel
 * « type-de-plan »; {@link #GENERALE} pour tout le type.
 *
 * <p>Un code, non une énumération : la source du type déclare ses déclinaisons, et un type de plan ajouté au
 * référentiel par l'établissement reçoit sa propre règle sans livraison.
 */
public record Declinaison(String code) {

    /* Déclaré avant GENERALE : la constante se construit en le lisant. */
    private static final Pattern CODE = Pattern.compile("\\*|[A-Za-z0-9][A-Za-z0-9-]{0,39}");

    /** Tout le type de document : la règle qui s'applique quand aucune règle propre n'est en vigueur. */
    public static final Declinaison GENERALE = new Declinaison("*");

    public Declinaison {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.declinaison-invalide",
                    "Déclinaison de type de document invalide : « {{declinaison}} ».",
                    ParametreDeRefus.texte("declinaison", String.valueOf(code)));
        }
    }

    public boolean estGenerale() {
        return equals(GENERALE);
    }
}
