package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.ParametresDuModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Les paramètres d'un module tels qu'ils valent dans un territoire ou une unité administrative
 * (critère 1.3 du Devis, ADR-0024).
 *
 * <p>Résolution, clé par clé, de la plus précise à la plus large : <strong>unité → territoire →
 * établissement → défaut du module</strong>. À chaque niveau, la dernière valeur dont la date d'effet
 * précède le jour lu l'emporte, comme pour l'établissement (DYN-05) : une surcharge ne réécrit pas le
 * passé. Une surcharge sans valeur rend la main au niveau suivant à partir de sa date.
 *
 * <p>Seuls les paramètres que le module déclare surchargeables se résolvent localement; les autres
 * valent pour tout l'établissement, quel que soit le lieu lu.
 */
public final class ParametresLocaux {

    private final ParametresDuModule etablissement;
    private final Set<String> localisables;
    private final List<SurchargeDeParametre> surcharges;

    public ParametresLocaux(ParametresDuModule etablissement, Set<String> localisables,
                            List<SurchargeDeParametre> surcharges) {
        for (String cle : localisables) {
            if (etablissement.schema().champ(cle).isEmpty()) {
                throw new ConfigurationInvalide("refus.domaine.organisation.parametre-module",
                        "« {{cle}} » n'est pas un paramètre du module « {{valeur}} ».",
                        ParametreDeRefus.texte("cle", String.valueOf(cle)),
                        ParametreDeRefus.texte("valeur", String.valueOf(etablissement.module().valeur())));
            }
        }
        this.etablissement = etablissement;
        this.localisables = new TreeSet<>(localisables);
        this.surcharges = surcharges.stream()
                .filter(surcharge -> surcharge.module().equals(etablissement.module()))
                .sorted(Comparator.comparing(SurchargeDeParametre::effectifDu)
                        .thenComparing(SurchargeDeParametre::saisieA))
                .toList();
    }

    public Set<String> localisables() {
        return Set.copyOf(localisables);
    }

    public ParametresDuModule deLEtablissement() {
        return etablissement;
    }

    /** Surcharges fixées pour cette cible, de la plus ancienne à la plus récente. */
    public List<SurchargeDeParametre> historique(CibleDeSurcharge cible) {
        return surcharges.stream().filter(surcharge -> surcharge.cible().equals(cible)).toList();
    }

    /** Valeur et provenance de chaque paramètre surchargeable, en ce lieu, ce jour-là. */
    public List<ValeurResolue> resoudre(LocalDate jour, Localisation lieu) {
        return localisables.stream().map(cle -> resoudre(cle, jour, lieu)).toList();
    }

    /** Ce dont hériterait un lieu sans surcharge : la valeur de l'établissement, ou le défaut. */
    public List<ValeurResolue> deLEtablissementLe(LocalDate jour) {
        return localisables.stream().map(cle -> deLEtablissementOuParDefaut(cle, jour)).toList();
    }

    /** La configuration complète du module en ce lieu : celle de l'établissement, surchargée. */
    public ConfigurationDeModule enVigueurLe(LocalDate jour, Localisation lieu) {
        Map<String, String> valeurs = new TreeMap<>(etablissement.enVigueurLe(jour).valeurs());
        resoudre(jour, lieu).forEach(resolue -> valeurs.put(resolue.cle(), resolue.valeur()));
        return etablissement.schema().appliquer(etablissement.module(), valeurs);
    }

    /**
     * Fixe une valeur pour un territoire ou une unité, à partir d'aujourd'hui au plus tôt — ou, sans
     * valeur, y rétablit la valeur héritée.
     */
    public SurchargeDeParametre surcharger(CibleDeSurcharge cible, String cle, String brute,
                                           LocalDate effectifDu, LocalDate aujourdHui, String auteur,
                                           Instant maintenant) {
        if (!localisables.contains(cle)) {
            throw new ConfigurationInvalide("refus.domaine.organisation.vaut-etablissement-regle-territoire-unite",
                    "« {{cle}} » vaut pour tout l'établissement : il ne se règle ni par territoire ni par "
                    + "unité.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        LocalDate du = effectifDu == null ? aujourdHui : effectifDu;
        if (du.isBefore(aujourdHui)) {
            throw new ConfigurationInvalide("refus.domaine.organisation.parametre-applique-retroactivement-choisissez-aujourd-hui-date",
                    "Un paramètre ne s'applique pas rétroactivement : choisissez aujourd'hui ou une date "
                    + "future.");
        }
        ChampDeConfiguration champ = etablissement.schema().champ(cle).orElseThrow();
        Optional<String> valeur = brute == null || brute.isBlank()
                ? Optional.empty() : Optional.of(champ.valider(brute));
        return new SurchargeDeParametre(cible, etablissement.module(), cle, valeur, du, auteur, maintenant);
    }

    private ValeurResolue resoudre(String cle, LocalDate jour, Localisation lieu) {
        return lieu.codeUnite().flatMap(unite -> enVigueur(CibleDeSurcharge.unite(unite), cle, jour))
                .or(() -> enVigueur(CibleDeSurcharge.territoire(lieu.codeTerritoire()), cle, jour))
                .orElseGet(() -> deLEtablissementOuParDefaut(cle, jour));
    }

    private Optional<ValeurResolue> enVigueur(CibleDeSurcharge cible, String cle, LocalDate jour) {
        return surcharges.stream()
                .filter(surcharge -> surcharge.cible().equals(cible) && surcharge.cle().equals(cle)
                        && !surcharge.effectifDu().isAfter(jour))
                .reduce((precedente, suivante) -> suivante)
                .flatMap(SurchargeDeParametre::valeur)
                .map(valeur -> ValeurResolue.de(cible, cle, valeur));
    }

    private ValeurResolue deLEtablissementOuParDefaut(String cle, LocalDate jour) {
        return etablissement.historique().stream()
                .filter(valeur -> valeur.cle().equals(cle) && !valeur.effectifDu().isAfter(jour))
                .reduce((precedente, suivante) -> suivante)
                .map(ValeurDeParametre::valeur)
                .map(valeur -> new ValeurResolue(cle, valeur, ValeurResolue.ETABLISSEMENT, ""))
                .orElseGet(() -> new ValeurResolue(cle,
                        etablissement.schema().champ(cle).orElseThrow().defaut(), ValeurResolue.DEFAUT, ""));
    }
}
