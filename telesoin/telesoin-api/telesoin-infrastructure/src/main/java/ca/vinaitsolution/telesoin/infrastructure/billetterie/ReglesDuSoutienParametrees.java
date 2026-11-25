package ca.vinaitsolution.telesoin.infrastructure.billetterie;

import ca.vinaitsolution.telesoin.domain.billetterie.CalendrierDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.DelaiCible;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.ReglesDuSoutien;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Lit les règles du soutien dans les réglages de la plateforme (préfixe {@code telesoin.billetterie}, ADR-0105) :
 * heures de soutien, jours fériés, cibles de prise en charge et de résolution par priorité, délai de réouverture.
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
     */
    public static ReglesDuSoutien lire(UnaryOperator<String> reglage, ZoneId fuseau) {
        UnaryOperator<String> lu = nom -> Optional.ofNullable(reglage.apply(PREFIXE + nom)).orElse("").strip();
        CalendrierDeSoutien calendrier = new CalendrierDeSoutien(fuseau, heure(lu.apply("ouverture"), "08:00"),
                heure(lu.apply("fermeture"), "17:00"), joursFeries(lu.apply("jours-feries")));
        return new ReglesDuSoutien(calendrier, DelaiCible.depuisLaNotation(lu.apply("prise-en-charge-generale")),
                parPriorite(lu, "reponse."), parPriorite(lu, "resolution."),
                Optional.of(lu.apply("delai-de-reouverture")).filter(valeur -> !valeur.isEmpty()).map(Duration::parse));
    }

    private static LocalTime heure(String valeur, String parDefaut) {
        return LocalTime.parse(valeur.isEmpty() ? parDefaut : valeur);
    }

    private static Set<LocalDate> joursFeries(String liste) {
        return Arrays.stream(liste.split(",")).map(String::strip).filter(jour -> !jour.isEmpty())
                .map(LocalDate::parse).collect(Collectors.toSet());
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
