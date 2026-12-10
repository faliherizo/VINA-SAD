package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Schéma de configuration d'un module (DYN-SA-05) : la liste de ses champs.
 *
 * <p>Déclaré par le code du module, jamais saisi : c'est ce qui garantit que tout ce qu'un
 * établissement peut régler est effectivement lu par quelqu'un.
 */
public record SchemaDeConfiguration(List<ChampDeConfiguration> champs) {

    public SchemaDeConfiguration {
        champs = champs == null ? List.of() : List.copyOf(champs);
        Set<String> vues = new HashSet<>();
        for (ChampDeConfiguration champ : champs) {
            if (!vues.add(champ.cle())) {
                throw new ConfigurationInvalide("refus.domaine.plateforme.champ-declare-deux-fois",
                        "Champ « {{cle}} » déclaré deux fois.",
                        ParametreDeRefus.texte("cle", String.valueOf(champ.cle())));
            }
        }
    }

    public static SchemaDeConfiguration vide() {
        return new SchemaDeConfiguration(List.of());
    }

    public Optional<ChampDeConfiguration> champ(String cle) {
        return champs.stream().filter(champ -> champ.cle().equals(cle)).findFirst();
    }

    /**
     * Valide et complète une saisie : clés inconnues refusées, valeurs canonisées, défauts appliqués
     * aux champs omis. La configuration rendue est donc toujours complète.
     */
    public ConfigurationDeModule appliquer(CleDeModule module, Map<String, String> saisie) {
        Map<String, String> valeurs = saisie == null ? Map.of() : saisie;
        for (String cle : valeurs.keySet()) {
            if (champ(cle).isEmpty()) {
                throw new ConfigurationInvalide("refus.domaine.plateforme.module-connait-reglage",
                        "Le module « {{valeur}} » ne connaît pas le réglage « {{cle}} ».",
                        ParametreDeRefus.texte("valeur", String.valueOf(module.valeur())),
                        ParametreDeRefus.texte("cle", String.valueOf(cle)));
            }
        }
        TreeMap<String, String> retenues = new TreeMap<>();
        for (ChampDeConfiguration champ : champs) {
            String brute = valeurs.get(champ.cle());
            if (brute != null && !brute.isBlank()) {
                retenues.put(champ.cle(), champ.valider(brute));
            } else if (champ.defaut() != null) {
                retenues.put(champ.cle(), champ.defaut());
            }
        }
        return new ConfigurationDeModule(module, retenues);
    }

    public ConfigurationDeModule parDefaut(CleDeModule module) {
        return appliquer(module, Map.of());
    }
}
