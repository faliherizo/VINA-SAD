package ca.vinaitsolution.telesoin.infrastructure.billetterie;

import ca.vinaitsolution.telesoin.domain.billetterie.CalendrierDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.DelaiCible;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.ReglesDuSoutien;
import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Lit les règles du soutien dans les réglages de la plateforme (préfixe {@code telesoin.billetterie}, ADR-0105) :
 * heures de soutien, cibles de prise en charge et de résolution par priorité, délai de réouverture. Les jours fériés
 * ne sont pas un réglage : c'est la liste que l'exploitation tient (ADR-0192), lue à chaque calcul.
 *
 * <p>Une cible absente ou vide est « non fixée » : rien n'est calculé pour elle. Un réglage illisible fait refuser le
 * démarrage, plutôt que de servir des échéances fausses.
 */
public final class ReglesDuSoutienParametrees {

    static final String PREFIXE = "telesoin.billetterie.";

    private ReglesDuSoutienParametrees() {
    }

    /**
     * @param reglage la valeur d'un réglage par son nom complet, {@code null} s'il n'est pas défini
     * @param fuseau  le fuseau de la plateforme (heure du Québec)
     * @param feries  les jours fériés du contrat
     */
    public static ReglesDuSoutien lire(UnaryOperator<String> reglage, ZoneId fuseau, JoursFeries feries) {
        UnaryOperator<String> lu = nom -> Optional.ofNullable(reglage.apply(PREFIXE + nom)).orElse("").strip();
        CalendrierDeSoutien calendrier = new CalendrierDeSoutien(fuseau, heure(lu.apply("ouverture"), "08:00"),
                heure(lu.apply("fermeture"), "17:00"), feries);
        return new ReglesDuSoutien(calendrier, DelaiCible.depuisLaNotation(lu.apply("prise-en-charge-generale")),
                parPriorite(lu, "reponse."), parPriorite(lu, "resolution."),
                Optional.of(lu.apply("delai-de-reouverture")).filter(valeur -> !valeur.isEmpty()).map(Duration::parse));
    }

    private static LocalTime heure(String valeur, String parDefaut) {
        return LocalTime.parse(valeur.isEmpty() ? parDefaut : valeur);
    }

    private static Map<PrioriteDeSoutien, DelaiCible> parPriorite(UnaryOperator<String> lu, String famille) {
        Map<PrioriteDeSoutien, DelaiCible> cibles = new EnumMap<>(PrioriteDeSoutien.class);
        for (PrioriteDeSoutien priorite : PrioriteDeSoutien.values()) {
            DelaiCible.depuisLaNotation(lu.apply(famille + priorite.name()))
                    .ifPresent(cible -> cibles.put(priorite, cible));
        }
        return cibles;
    }
}
