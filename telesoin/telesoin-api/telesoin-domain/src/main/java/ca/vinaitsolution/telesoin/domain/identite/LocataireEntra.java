package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Le locataire Microsoft Entra ID d'un fournisseur ({@code tid}, un GUID; ADR-0249).
 *
 * <p>Un locataire Microsoft n'est pas un établissement : plusieurs établissements peuvent relever du même. Le
 * locataire déclaré sert à une vérification explicite du {@code tid} de chaque jeton, en défense en profondeur de
 * l'émetteur, qui le contient déjà.
 */
public record LocataireEntra(String valeur) {

    private static final Pattern GUID = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    public LocataireEntra {
        String net = valeur == null ? "" : valeur.strip().toLowerCase(Locale.ROOT);
        if (!GUID.matcher(net).matches()) {
            throw new RegleMetierViolee("refus.domaine.identite.locataire-entra-guid",
                    "Le locataire Entra ID (Tenant ID) est un GUID, par exemple "
                    + "« 72f988bf-86f1-41af-91ab-2d7cd011db47 ».");
        }
        valeur = net;
    }

    /** Le locataire saisi, ou rien si le champ est vide. */
    public static LocataireEntra ouAucun(String saisi) {
        return saisi == null || saisi.isBlank() ? null : new LocataireEntra(saisi);
    }

    /** Ce jeton atteste-t-il ce locataire ? La comparaison ignore la casse, comme Entra ID. */
    public boolean concordeAvec(String tid) {
        return tid != null && valeur.equals(tid.strip().toLowerCase(Locale.ROOT));
    }
}
