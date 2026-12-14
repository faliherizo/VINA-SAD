package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Les niveaux de garantie qu'un fournisseur d'identité citoyenne atteste dans la revendication {@code acr} (OpenID
 * Connect Core 1.0, § 2), <strong>du plus faible au plus élevé</strong> (US-649, ADR-0264).
 *
 * <p>Les valeurs sont une donnée de la configuration, jamais une constante du code : celles du service gouvernemental
 * restent à confirmer par l'entente (⛔), et la doublure de démonstration publie les siennes. Une valeur que l'échelle
 * ne nomme pas n'atteint aucun niveau : refus par défaut.
 *
 * @param niveaux de 1 à 8 valeurs distinctes, sans espace, dans l'ordre croissant de garantie
 */
public record EchelleDeGarantie(List<String> niveaux) {

    static final int NIVEAUX_MAXIMUM = 8;

    private static final Pattern NIVEAU = Pattern.compile("[A-Za-z0-9_.:/#-]{1,128}");

    public EchelleDeGarantie {
        List<String> nets = new ArrayList<>();
        for (String niveau : niveaux == null ? List.<String>of() : niveaux) {
            String net = niveau == null ? "" : niveau.strip();
            if (!NIVEAU.matcher(net).matches()) {
                throw new RegleMetierViolee("refus.domaine.identite.niveau-de-garantie-invalide",
                        "Niveau de garantie invalide : « {{niveau}} ». Un niveau est une valeur sans espace d'au plus "
                        + "128 caractères.", ParametreDeRefus.texte("niveau", String.valueOf(niveau)));
            }
            nets.add(net);
        }
        Set<String> distincts = new LinkedHashSet<>(nets);
        if (distincts.isEmpty() || distincts.size() != nets.size() || nets.size() > NIVEAUX_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.identite.echelle-de-garantie-1-8-niveaux-distincts",
                    "L'échelle de garantie compte de 1 à 8 niveaux distincts, du plus faible au plus élevé.");
        }
        niveaux = List.copyOf(nets);
    }

    /** L'échelle telle qu'elle se conserve : les niveaux séparés par une espace. */
    public static EchelleDeGarantie lue(String separesParDesEspaces) {
        String texte = separesParDesEspaces == null ? "" : separesParDesEspaces.strip();
        return new EchelleDeGarantie(texte.isEmpty() ? List.of() : Arrays.asList(texte.split("\\s+")));
    }

    public String enTexte() {
        return String.join(" ", niveaux);
    }

    public boolean nomme(String niveau) {
        return rang(niveau) >= 0;
    }

    /** Le niveau attesté atteint-il le minimum ? Faux pour un niveau absent ou que l'échelle ne nomme pas. */
    public boolean atteint(String attestee, String minimum) {
        int rang = rang(attestee);
        return rang >= 0 && rang >= rang(minimum);
    }

    /** Le rang du niveau, ou -1 : une liste immuable refuse de chercher une valeur nulle. */
    private int rang(String niveau) {
        return niveau == null ? -1 : niveaux.indexOf(niveau);
    }
}
