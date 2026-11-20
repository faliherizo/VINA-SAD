package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * La charge de travail d'une équipe et de chacun de ses intervenants sur une période (critère 5.9 du Devis,
 * ADR-0045) : planifié contre réalisé, en minutes. Calcul pur, sur les activités que livre le port.
 *
 * <p>Deux mesures distinctes, que l'écran nomme chacune :
 * <ul>
 *   <li><strong>l'équipe</strong> compte chacune de <em>ses</em> activités une fois — une intervention conjointe
 *       d'une heure fait une heure d'activité —, assignées ou non, et les répartit par mode d'intervention;</li>
 *   <li><strong>chaque intervenant</strong> compte toutes les activités où il est assigné, celles d'une autre
 *       équipe à laquelle il prête main-forte comprises — la même intervention conjointe fait une heure pour
 *       chacun des deux.</li>
 * </ul>
 * Chaque membre de l'équipe a sa ligne, même sans activité : une charge nulle se voit.
 */
public record ChargeDeTravail(Heures equipe, Heures nonAssignees, SortedMap<String, Heures> parIntervenant,
                             Map<IdentifiantValeur, Heures> parMode) {

    public ChargeDeTravail {
        parIntervenant = Collections.unmodifiableSortedMap(new TreeMap<>(parIntervenant));
        parMode = Map.copyOf(parMode);
    }

    /**
     * @param activites les activités de l'équipe et celles de ses membres, déjà filtrées
     * @param membres   les intervenants de l'équipe
     */
    public static ChargeDeTravail calculer(Collection<ActiviteDeTravail> activites, IdentifiantEquipe equipe,
                                           Set<String> membres) {
        SortedMap<String, Heures> parIntervenant = new TreeMap<>();
        membres.forEach(membre -> parIntervenant.put(membre, Heures.AUCUNE));
        Map<IdentifiantValeur, Heures> parMode = new HashMap<>();
        Heures deLEquipe = Heures.AUCUNE;
        Heures nonAssignees = Heures.AUCUNE;
        for (ActiviteDeTravail activite : activites) {
            if (!activite.compte()) {
                continue;
            }
            boolean sienne = activite.equipe().equals(equipe);
            for (String intervenant : activite.intervenants()) {
                if (sienne || membres.contains(intervenant)) {
                    parIntervenant.merge(intervenant, Heures.AUCUNE.plus(activite), ChargeDeTravail::additionner);
                }
            }
            if (sienne) {
                deLEquipe = deLEquipe.plus(activite);
                parMode.merge(activite.mode(), Heures.AUCUNE.plus(activite), ChargeDeTravail::additionner);
                nonAssignees = activite.estAssignee() ? nonAssignees : nonAssignees.plus(activite);
            }
        }
        return new ChargeDeTravail(deLEquipe, nonAssignees, parIntervenant, parMode);
    }

    private static Heures additionner(Heures une, Heures autre) {
        return new Heures(une.minutesPlanifiees() + autre.minutesPlanifiees(),
                une.minutesRealisees() + autre.minutesRealisees(), une.activites() + autre.activites());
    }
}
