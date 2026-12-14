package ca.vinaitsolution.telesoin.domain.identite;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * L'identifiant d'objet d'une personne dans Microsoft Entra ID ({@code oid}, un GUID; ADR-0249, ADR-0261).
 *
 * <p>Stable dans le locataire, et le même quelle que soit l'application : c'est ce que l'administration d'un
 * établissement peut lire au portail Entra ID pour préparer une liaison, alors que le sujet ({@code sub}) est propre à
 * chaque inscription d'application et ne se lit qu'au jeton.
 */
public record ObjetEntra(String valeur) {

    private static final Pattern GUID = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    public ObjetEntra {
        String net = valeur == null ? "" : valeur.strip().toLowerCase(Locale.ROOT);
        if (!GUID.matcher(net).matches()) {
            throw new LiaisonPrepareeImpossible("refus.domaine.identite.objet-entra-guid",
                    "L'identifiant d'objet Entra ID (Object ID) est un GUID, par exemple "
                    + "« 3f2504e0-4f89-41d3-9a0c-0305e82c3301 ».");
        }
        valeur = net;
    }

    /** L'identifiant saisi, ou rien si le champ est vide. */
    public static ObjetEntra ouAucun(String saisi) {
        return saisi == null || saisi.isBlank() ? null : new ObjetEntra(saisi);
    }

    /** Ce jeton atteste-t-il cet objet? La comparaison ignore la casse, comme Entra ID. */
    public boolean concordeAvec(String oid) {
        return oid != null && valeur.equals(oid.strip().toLowerCase(Locale.ROOT));
    }
}
