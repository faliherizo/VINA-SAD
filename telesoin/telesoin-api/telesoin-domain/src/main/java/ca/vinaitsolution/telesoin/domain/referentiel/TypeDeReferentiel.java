package ca.vinaitsolution.telesoin.domain.referentiel;

import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.SchemaDeConfiguration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Un type de référentiel, déclaré par le code de son module (ADR-0006, US-201).
 *
 * <p>Le code déclare la <em>forme</em> — les attributs sémantiques que le code lit (ADR-0004), le
 * type parent d'une liste hiérarchique, les valeurs de départ —; l'établissement en administre le
 * <em>contenu</em>. C'est ce partage qui permet d'ajouter « Visite conjointe » sans livraison, tout
 * en laissant le code décider par attribut (« compte comme visite réalisée »), jamais par code.
 *
 * @param typeParent type dont chaque valeur de celui-ci relève (liste dépendante), ou {@code null}
 */
public record TypeDeReferentiel(String cle, CleDeModule module, SchemaDeConfiguration attributs,
                                String typeParent, List<SemenceDeValeur> semence) {

    private static final Pattern CLE = Pattern.compile("[a-z][a-z0-9]*(-[a-z0-9]+)*");

    public TypeDeReferentiel {
        if (cle == null || !CLE.matcher(cle).matches() || cle.length() > 60) {
            throw new ReferentielInvalide("Clé de type de référentiel invalide : « %s ».".formatted(cle));
        }
        if (module == null) {
            throw new ReferentielInvalide("Le type « %s » appartient à un module.".formatted(cle));
        }
        if (cle.equals(typeParent)) {
            throw new ReferentielInvalide("Le type « %s » ne peut relever de lui-même.".formatted(cle));
        }
        attributs = attributs == null ? SchemaDeConfiguration.vide() : attributs;
        semence = List.copyOf(semence == null ? List.of() : semence);
        Set<String> codes = new HashSet<>();
        for (SemenceDeValeur valeur : semence) {
            if (!codes.add(valeur.code())) {
                throw new ReferentielInvalide("La semence de « %s » répète « %s ».".formatted(cle, valeur.code()));
            }
            attributs.appliquer(module, valeur.attributs());
            if ((typeParent == null) != (valeur.codeParent() == null)) {
                throw new ReferentielInvalide("La semence « %s » de « %s » %s.".formatted(valeur.code(), cle,
                        typeParent == null ? "ne relève d'aucun parent" : "relève d'un parent"));
            }
        }
    }

    /** Déclaration d'un type, à compléter par {@link #attribut}, {@link #sous} et {@link #valeurs}. */
    public static TypeDeReferentiel declarer(String cle, String module) {
        return new TypeDeReferentiel(cle, new CleDeModule(module), null, null, List.of());
    }

    public TypeDeReferentiel attribut(ChampDeConfiguration champ) {
        List<ChampDeConfiguration> champs = new ArrayList<>(attributs.champs());
        champs.add(champ);
        return new TypeDeReferentiel(cle, module, new SchemaDeConfiguration(champs), typeParent, semence);
    }

    public TypeDeReferentiel sous(String parent) {
        return new TypeDeReferentiel(cle, module, attributs, parent, semence);
    }

    public TypeDeReferentiel valeurs(SemenceDeValeur... valeurs) {
        List<SemenceDeValeur> toutes = new ArrayList<>(semence);
        toutes.addAll(List.of(valeurs));
        return new TypeDeReferentiel(cle, module, attributs, typeParent, toutes);
    }

    public Optional<String> parent() {
        return Optional.ofNullable(typeParent);
    }
}
