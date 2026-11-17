package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.ObjetACycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ce que les tâches acceptent d'un cycle de vie configuré (DYN-08).
 *
 * <p>Les natures sont celles de {@link EtatTache} : c'est elles que lisent la file, les compteurs et
 * le calcul des retards. Le cycle par défaut est exactement celui que le code imposait avant DYN-08,
 * de sorte qu'un établissement qui ne configure rien ne voit aucun changement.
 */
public final class CycleDeVieDesTaches {

    public static final String OBJET = "tache";
    static final String PERMISSION = "telesurveillance.taches.gerer";

    private static final DefinitionDeCycleDeVie.Contenu PAR_DEFAUT = new DefinitionDeCycleDeVie.Contenu(
            "A_FAIRE",
            List.of(new EtatDuCycle("A_FAIRE", "À faire", EtatTache.A_FAIRE.name()),
                    new EtatDuCycle("EN_COURS", "En cours", EtatTache.EN_COURS.name()),
                    new EtatDuCycle("FAITE", "Faite", EtatTache.FAITE.name()),
                    new EtatDuCycle("ANNULEE", "Annulée", EtatTache.ANNULEE.name())),
            List.of(new TransitionDuCycle("DEMARRER", "Démarrer", "A_FAIRE", "EN_COURS", PERMISSION, false),
                    new TransitionDuCycle("TERMINER", "Terminer", "A_FAIRE", "FAITE", PERMISSION, false),
                    new TransitionDuCycle("TERMINER", "Terminer", "EN_COURS", "FAITE", PERMISSION, false),
                    new TransitionDuCycle("ANNULER", "Annuler", "A_FAIRE", "ANNULEE", PERMISSION, true),
                    new TransitionDuCycle("ANNULER", "Annuler", "EN_COURS", "ANNULEE", PERMISSION, true)));

    public static final ObjetACycleDeVie DECLARATION = new ObjetACycleDeVie(OBJET,
            Arrays.stream(EtatTache.values()).map(Enum::name).collect(Collectors.toSet()),
            Set.of(EtatTache.FAITE.name(), EtatTache.ANNULEE.name()),
            EtatTache.A_FAIRE.name(), PAR_DEFAUT);

    private CycleDeVieDesTaches() {
    }
}
