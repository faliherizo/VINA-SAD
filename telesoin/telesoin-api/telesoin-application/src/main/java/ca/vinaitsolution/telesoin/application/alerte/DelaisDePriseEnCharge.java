package ca.vinaitsolution.telesoin.application.alerte;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Le délai de prise en charge attendu pour chaque niveau d'alerte, au-delà duquel la file signale
 * l'escalade (section 10.2 de l'avis; ADR-0108).
 *
 * <p>Un paramètre daté de l'établissement, un par niveau, et non plus une constante : les quatre
 * niveaux et leur ordre restent ceux du code — les règles d'alerte communes les désignent —, mais le
 * temps qu'une équipe se donne pour prendre une alerte en charge dépend de son organisation (garde de
 * nuit, centrale de télésurveillance ou non). Le défaut est la valeur livrée du niveau.
 */
@FunctionalInterface
public interface DelaisDePriseEnCharge {

    /** Module qui déclare les paramètres : celui de la télésurveillance, où vivent les alertes. */
    String MODULE = "telesurveillance";

    /** Une semaine : une alerte qu'on se donne plus de temps pour prendre en charge n'en est plus une. */
    long MAXIMUM_MINUTES = 7 * 24 * 60L;

    Duration delai(IdentifiantEtablissement etablissement, NiveauAlerte niveau);

    /** Les délais de l'établissement, lus une fois pour toute une file. */
    default Map<NiveauAlerte, Duration> parNiveau(IdentifiantEtablissement etablissement) {
        Map<NiveauAlerte, Duration> delais = new EnumMap<>(NiveauAlerte.class);
        for (NiveauAlerte niveau : NiveauAlerte.values()) {
            delais.put(niveau, delai(etablissement, niveau));
        }
        return delais;
    }

    /** Clé du paramètre entier, en minutes : {@code delaiPriseEnChargeCritiqueMinutes}. */
    static String parametre(NiveauAlerte niveau) {
        String nom = niveau.name().toLowerCase(Locale.ROOT);
        return "delaiPriseEnCharge" + Character.toUpperCase(nom.charAt(0)) + nom.substring(1) + "Minutes";
    }

    /** Les champs que déclare le module, un par niveau, de une minute à une semaine. */
    static List<ChampDeConfiguration> champs() {
        return Arrays.stream(NiveauAlerte.values())
                .map(niveau -> ChampDeConfiguration.entier(parametre(niveau), 1, MAXIMUM_MINUTES,
                        niveau.delaiPriseEnChargeMinutes()))
                .toList();
    }

    /** Les délais lus dans les paramètres de l'établissement, à la date du jour de son calendrier. */
    static DelaisDePriseEnCharge selon(ParametresDEtablissement parametres) {
        return new DelaisDePriseEnCharge() {
            @Override
            public Duration delai(IdentifiantEtablissement etablissement, NiveauAlerte niveau) {
                return parNiveau(etablissement).get(niveau);
            }

            @Override
            public Map<NiveauAlerte, Duration> parNiveau(IdentifiantEtablissement etablissement) {
                ConfigurationDeModule enVigueur = parametres.enVigueur(etablissement, MODULE);
                Map<NiveauAlerte, Duration> delais = new EnumMap<>(NiveauAlerte.class);
                for (NiveauAlerte niveau : NiveauAlerte.values()) {
                    delais.put(niveau, Duration.ofMinutes(enVigueur.entier(parametre(niveau))));
                }
                return delais;
            }
        };
    }

    /** Les délais livrés, pour un cas d'utilisation construit sans paramètres. */
    static DelaisDePriseEnCharge parDefaut() {
        return (etablissement, niveau) -> Duration.ofMinutes(niveau.delaiPriseEnChargeMinutes());
    }
}
