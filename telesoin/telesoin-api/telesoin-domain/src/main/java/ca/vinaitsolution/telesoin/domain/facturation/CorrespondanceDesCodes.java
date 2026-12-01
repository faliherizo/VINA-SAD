package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Ce que valent les codes d'un fichier de facture chez l'établissement (critère 9.1, ADR-0110) : unités, services
 * (vers le code du référentiel) et prestataires (vers le partenaire). Un code de service absent se garde tel quel.
 */
public record CorrespondanceDesCodes(Map<String, UniteFacturee> unites, Map<String, String> services,
                                     Map<String, UUID> prestataires) {

    public static final int CODES_MAXIMUM = 500;
    public static final int CODE_MAXIMUM = 60;

    public CorrespondanceDesCodes {
        unites = verifier(unites, UnaryOperator.identity());
        services = verifier(services, CorrespondanceDesCodes::code);
        prestataires = verifier(prestataires, UnaryOperator.identity());
    }

    public static CorrespondanceDesCodes aucune() {
        return new CorrespondanceDesCodes(Map.of(), Map.of(), Map.of());
    }

    private static <V> Map<String, V> verifier(Map<String, V> codes, UnaryOperator<V> valeur) {
        if (codes == null) {
            return Map.of();
        }
        if (codes.size() > CODES_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.facturation.table-correspondance-tient-plus-codes",
                    "Une table de correspondance tient au plus {{codesMaximum}} codes.",
                    ParametreDeRefus.texte("codesMaximum", String.valueOf(CODES_MAXIMUM)));
        }
        return codes.entrySet().stream().collect(Collectors.toUnmodifiableMap(entree -> code(entree.getKey()),
                entree -> valeur.apply(exiger(entree.getValue())), (premiere, seconde) -> {
                    throw new RegleMetierViolee("refus.domaine.facturation.code-fichier-traduit-fois",
                            "Un code du fichier ne se traduit qu'une fois.");
                }));
    }

    private static <V> V exiger(V valeur) {
        if (valeur == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.chaque-code-fichier-sa-correspondance",
                    "Chaque code du fichier a sa correspondance.");
        }
        return valeur;
    }

    private static String code(String code) {
        return TexteDeFormat.exiger(code, CODE_MAXIMUM, "Un code de correspondance");
    }
}
