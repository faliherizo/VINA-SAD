package ca.vinaitsolution.telesoin.application.billetterie;

import ca.vinaitsolution.telesoin.domain.billetterie.CalendrierDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.DelaiCible;
import ca.vinaitsolution.telesoin.domain.billetterie.IndicateursDeDelai;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.ReglesDuSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SyntheseDeLaBilletterie;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Le soutien d'un mois au rapport d'exploitation (Devis 13.8 : « les délais de prise en charge et de
 * rétablissement »; ADR-0105) : demandes ouvertes, par priorité, respect des cibles et délais réels, et les cibles
 * elles-mêmes, dites en clair — « non fixé » quand aucune ne l'est, plutôt qu'un chiffre inventé.
 *
 * @param calendrier les heures de soutien où se comptent les heures ouvrables, en clair
 */
public record VueDuRapportDuSoutien(String mois, String fuseau, Instant debut, Instant fin, String calendrier,
                                    long demandes, List<Compte> parPriorite, long nonQualifiees,
                                    long ouvertesParLaSupervision, Indicateurs priseEnCharge, Indicateurs resolution,
                                    String priseEnChargeGenerale, List<Cible> cibles, String source) {

    static final String NON_FIXE = "non fixé";
    static final String SOURCE = "Billetterie du soutien de Télésoin (ADR-0105) : demandes des établissements et "
            + "demandes ouvertes par la supervision (alertes P1 et P2); délais jugés aux cibles paramétrées (Devis 14.1, "
            + "Contrat 10.19.03), heures de soutien technique à confirmer (Q-14.2).";

    public record Compte(PrioriteDeSoutien priorite, long nombre) {
    }

    /** Le respect d'un délai sur les demandes du mois; délais réels en minutes d'horloge, {@code null} si aucun. */
    public record Indicateurs(long respectes, long depasses, long enCours, long sansCible, Long moyenMinutes,
                              Long plusLongMinutes) {

        static Indicateurs de(IndicateursDeDelai indicateurs) {
            return new Indicateurs(indicateurs.respectes(), indicateurs.depasses(), indicateurs.enCours(),
                    indicateurs.sansCible(), minutes(indicateurs.moyen()), minutes(indicateurs.plusLong()));
        }

        private static Long minutes(Optional<Duration> duree) {
            return duree.map(Duration::toMinutes).orElse(null);
        }
    }

    /** Les cibles d'une priorité, en clair. */
    public record Cible(PrioriteDeSoutien priorite, String definition, String reponse, String resolution) {
    }

    static VueDuRapportDuSoutien de(YearMonth mois, SyntheseDeLaBilletterie synthese, ReglesDuSoutien regles) {
        CalendrierDeSoutien heures = regles.calendrier();
        return new VueDuRapportDuSoutien(mois.toString(), heures.fuseau().getId(), synthese.periode().debut(),
                synthese.periode().fin(), "%s à %s, du lundi au vendredi, hors %d jour(s) férié(s) paramétré(s)"
                        .formatted(heures.ouverture(), heures.fermeture(), heures.joursFeries().dates().size()),
                synthese.billets().size(),
                synthese.parPriorite().entrySet().stream().map(compte -> new Compte(compte.getKey(), compte.getValue()))
                        .toList(),
                synthese.nonQualifiees(), synthese.ouvertesParLaSupervision(), Indicateurs.de(synthese.priseEnCharge()),
                Indicateurs.de(synthese.resolution()), enClair(regles.priseEnChargeGenerale()),
                Arrays.stream(PrioriteDeSoutien.values()).map(priorite -> new Cible(priorite, priorite.definition(),
                        enClair(regles.reponse(priorite)), enClair(regles.resolution(priorite)))).toList(),
                SOURCE);
    }

    private static String enClair(Optional<DelaiCible> cible) {
        return cible.map(DelaiCible::enClair).orElse(NON_FIXE);
    }
}
