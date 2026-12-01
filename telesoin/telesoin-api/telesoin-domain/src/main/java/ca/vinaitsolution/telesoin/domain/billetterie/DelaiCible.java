package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * Un délai cible du soutien, tel que le Contrat 10.19.03 et le Devis 14.1 l'écrivent (ADR-0105) : en heures de
 * soutien, en heures d'horloge, ou selon que la demande arrive pendant ou hors des heures de soutien (niveaux 1 et 2 :
 * « 30 minutes pendant les heures de soutien technique, 3 heures en dehors »).
 *
 * <p>Il se paramètre par une notation courte, sur des durées ISO-8601 : {@code ouvrables:PT2H}, {@code horloge:PT3H},
 * {@code reception:PT30M/PT3H}. Une notation vide dit « non fixé » : aucun délai n'est alors calculé, plutôt qu'un
 * chiffre inventé.
 */
public sealed interface DelaiCible {

    /** L'échéance d'un délai qui court depuis l'instant donné. */
    Instant echeance(Instant depuis, CalendrierDeSoutien calendrier);

    /** Le délai dit en clair, pour l'écran et le rapport. */
    String enClair();

    /** Le délai que dit la notation; vide si elle est vide. */
    static Optional<DelaiCible> depuisLaNotation(String notation) {
        if (notation == null || notation.isBlank()) {
            return Optional.empty();
        }
        String[] parties = notation.strip().split(":", 2);
        try {
            return Optional.of(switch (parties[0]) {
                case "ouvrables" -> new EnHeuresOuvrables(Duration.parse(parties[1]));
                case "horloge" -> new EnHeuresDHorloge(Duration.parse(parties[1]));
                case "reception" -> selonLaReception(parties[1]);
                default -> throw illisible(notation);
            });
        } catch (DateTimeParseException | ArrayIndexOutOfBoundsException malformee) {
            throw illisible(notation);
        }
    }

    private static DelaiCible selonLaReception(String durees) {
        String[] deux = durees.split("/", 2);
        return new SelonLHeureDeReception(Duration.parse(deux[0]), Duration.parse(deux[1]));
    }

    private static RegleMetierViolee illisible(String notation) {
        return new RegleMetierViolee("refus.domaine.billetterie.delai-cible-illisible-attendu-ouvrables-pt2h-horloge",
                "Délai cible illisible : « {{notation}} » (attendu : ouvrables:PT2H, horloge:PT3H ou reception:PT30M/PT3H).",
                ParametreDeRefus.texte("notation", String.valueOf(notation)));
    }

    private static Duration positive(Duration duree) {
        if (duree == null || duree.isNegative() || duree.isZero()) {
            throw new RegleMetierViolee("refus.domaine.billetterie.delai-cible-duree-positive",
                    "Un délai cible est une durée positive.");
        }
        return duree;
    }

    private static String heures(Duration duree) {
        long minutes = duree.toMinutes();
        return minutes % 60 == 0 ? (minutes / 60) + " h" : minutes + " min";
    }

    /** Compté en heures de soutien : la nuit, la fin de semaine et les jours fériés ne comptent pas. */
    record EnHeuresOuvrables(Duration duree) implements DelaiCible {
        public EnHeuresOuvrables {
            positive(duree);
        }

        @Override
        public Instant echeance(Instant depuis, CalendrierDeSoutien calendrier) {
            return calendrier.ajouter(depuis, duree);
        }

        @Override
        public String enClair() {
            return heures(duree) + " ouvrables";
        }
    }

    /** Compté à l'horloge, jour et nuit. */
    record EnHeuresDHorloge(Duration duree) implements DelaiCible {
        public EnHeuresDHorloge {
            positive(duree);
        }

        @Override
        public Instant echeance(Instant depuis, CalendrierDeSoutien calendrier) {
            return depuis.plus(duree);
        }

        @Override
        public String enClair() {
            return heures(duree) + " d'horloge";
        }
    }

    /** Un délai d'horloge qui dépend de l'heure de réception : pendant les heures de soutien, ou hors d'elles. */
    record SelonLHeureDeReception(Duration pendantLesHeures, Duration horsDesHeures) implements DelaiCible {
        public SelonLHeureDeReception {
            positive(pendantLesHeures);
            positive(horsDesHeures);
        }

        @Override
        public Instant echeance(Instant depuis, CalendrierDeSoutien calendrier) {
            return depuis.plus(calendrier.estOuvert(depuis) ? pendantLesHeures : horsDesHeures);
        }

        @Override
        public String enClair() {
            return heures(pendantLesHeures) + " pendant les heures de soutien, " + heures(horsDesHeures) + " en dehors";
        }
    }
}
