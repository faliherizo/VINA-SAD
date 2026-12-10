package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Configuration d'un module pour un établissement : des valeurs canoniques, déjà validées par le
 * schéma du module (DYN-SA-05). On ne la construit qu'à travers {@link SchemaDeConfiguration}.
 */
public record ConfigurationDeModule(CleDeModule module, SortedMap<String, String> valeurs) {

    public ConfigurationDeModule {
        if (module == null) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.configuration-porte-module",
                    "Une configuration porte son module.");
        }
        valeurs = Collections.unmodifiableSortedMap(new TreeMap<>(valeurs == null ? Map.of() : valeurs));
    }

    public Optional<String> valeur(String cle) {
        return Optional.ofNullable(valeurs.get(cle));
    }

    /** Lecture typée d'un champ entier; un champ absent est une erreur de programmation. */
    public long entier(String cle) {
        return Long.parseLong(exiger(cle));
    }

    public boolean booleen(String cle) {
        return Boolean.parseBoolean(exiger(cle));
    }

    public String texte(String cle) {
        return exiger(cle);
    }

    /** Lecture typée d'un champ {@link TypeDeChamp#FUSEAU}, déjà validé par le schéma. */
    public ZoneId fuseau(String cle) {
        return ZoneId.of(exiger(cle));
    }

    private String exiger(String cle) {
        return valeur(cle).orElseThrow(() -> new ConfigurationInvalide("refus.domaine.plateforme.module-reglage",
                "Le module « {{valeur}} » n'a pas de réglage « {{cle}} ».",
                ParametreDeRefus.texte("valeur", String.valueOf(module.valeur())),
                ParametreDeRefus.texte("cle", String.valueOf(cle))));
    }
}
