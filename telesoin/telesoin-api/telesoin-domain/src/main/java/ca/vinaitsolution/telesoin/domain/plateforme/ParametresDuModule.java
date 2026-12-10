package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Les paramètres d'un module pour un établissement : leur schéma, et l'historique des valeurs
 * fixées (DYN-05).
 *
 * <p>Une valeur s'applique à partir de sa date d'effet, jamais avant : un paramètre ne réécrit pas
 * le passé — un délai cible changé le 1er avril ne rend pas « en retard » des demandes de mars.
 */
public final class ParametresDuModule {

    private final CleDeModule module;
    private final SchemaDeConfiguration schema;
    private final List<ValeurDeParametre> historique;

    public ParametresDuModule(CleDeModule module, SchemaDeConfiguration schema, List<ValeurDeParametre> historique) {
        this.module = module;
        this.schema = schema;
        this.historique = historique.stream()
                .sorted(Comparator.comparing(ValeurDeParametre::effectifDu).thenComparing(ValeurDeParametre::saisieA))
                .toList();
    }

    public CleDeModule module() {
        return module;
    }

    public SchemaDeConfiguration schema() {
        return schema;
    }

    public List<ValeurDeParametre> historique() {
        return historique;
    }

    /** Valeurs en vigueur ce jour-là : la dernière fixée pour chaque clé, le défaut sinon. */
    public ConfigurationDeModule enVigueurLe(LocalDate jour) {
        Map<String, String> retenues = new TreeMap<>();
        for (ValeurDeParametre valeur : historique) {
            if (!valeur.effectifDu().isAfter(jour) && schema.champ(valeur.cle()).isPresent()) {
                retenues.put(valeur.cle(), valeur.valeur());
            }
        }
        return schema.appliquer(module, retenues);
    }

    /** Valeurs fixées pour une date future, qui ne s'appliquent pas encore. */
    public List<ValeurDeParametre> aVenir(LocalDate aujourdHui) {
        return historique.stream().filter(valeur -> valeur.effectifDu().isAfter(aujourdHui)).toList();
    }

    /** Fixe une valeur, validée par le schéma, à partir d'aujourd'hui au plus tôt. */
    public ValeurDeParametre fixer(String cle, String brute, LocalDate effectifDu, LocalDate aujourdHui,
                                   String auteur, Instant maintenant) {
        ChampDeConfiguration champ = schema.champ(cle).orElseThrow(() -> new ConfigurationInvalide("refus.domaine.plateforme.module-parametre",
                "Le module « {{valeur}} » n'a pas de paramètre « {{cle}} ».",
                ParametreDeRefus.texte("valeur", String.valueOf(module.valeur())),
                ParametreDeRefus.texte("cle", String.valueOf(cle))));
        LocalDate du = effectifDu == null ? aujourdHui : effectifDu;
        if (du.isBefore(aujourdHui)) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.parametre-applique-retroactivement-choisissez-aujourd-hui-date",
                    "Un paramètre ne s'applique pas rétroactivement : choisissez aujourd'hui ou une date "
                    + "future.");
        }
        return new ValeurDeParametre(module, cle, champ.valider(brute), du, auteur, maintenant);
    }
}
