package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Une période entre deux instants, début compris, fin exclue (critère 5.1 du Devis, ADR-0033).
 *
 * <p>Toute disponibilité se calcule en instants, non en heures locales : un quart de nuit le jour du
 * passage à l'heure normale dure une heure de plus que sur le papier, et c'est l'instant qui le dit. Les
 * heures locales ne servent qu'à saisir et à afficher, au fuseau de l'établissement.
 */
public record Intervalle(Instant debut, Instant fin) {

    public Intervalle {
        if (debut == null || fin == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.periode-debut-fin",
                    "Une période a un début et une fin.");
        }
        if (!fin.isAfter(debut)) {
            throw new RegleMetierViolee("refus.domaine.horaire.periode-finit-apres-son-debut",
                    "Une période finit après son début.");
        }
    }

    /** La période, ou rien si la fin ne suit pas le début — une heure sautée au printemps n'existe pas. */
    public static Optional<Intervalle> siNonVide(Instant debut, Instant fin) {
        return fin.isAfter(debut) ? Optional.of(new Intervalle(debut, fin)) : Optional.empty();
    }

    public Duration duree() {
        return Duration.between(debut, fin);
    }

    public boolean chevauche(Intervalle autre) {
        return debut.isBefore(autre.fin) && autre.debut.isBefore(fin);
    }

    public boolean contient(Intervalle autre) {
        return !autre.debut.isBefore(debut) && !autre.fin.isAfter(fin);
    }

    /** La part commune aux deux périodes, s'il y en a une. */
    public Optional<Intervalle> inter(Intervalle autre) {
        Instant plusTard = debut.isAfter(autre.debut) ? debut : autre.debut;
        Instant plusTot = fin.isBefore(autre.fin) ? fin : autre.fin;
        return siNonVide(plusTard, plusTot);
    }

    /** Ce qui reste de cette période une fois l'autre retirée : rien, une part ou deux. */
    public List<Intervalle> moins(Intervalle autre) {
        if (!chevauche(autre)) {
            return List.of(this);
        }
        List<Intervalle> reste = new ArrayList<>(2);
        siNonVide(debut, autre.debut).ifPresent(reste::add);
        siNonVide(autre.fin, fin).ifPresent(reste::add);
        return List.copyOf(reste);
    }

    /** Les périodes réunies : celles qui se chevauchent ou se touchent n'en font plus qu'une, dans l'ordre. */
    public static List<Intervalle> fusionner(Collection<Intervalle> periodes) {
        List<Intervalle> triees = periodes.stream().sorted(Comparator.comparing(Intervalle::debut)).toList();
        List<Intervalle> fusionnees = new ArrayList<>();
        for (Intervalle periode : triees) {
            int derniere = fusionnees.size() - 1;
            if (derniere >= 0 && !periode.debut.isAfter(fusionnees.get(derniere).fin)) {
                Intervalle precedente = fusionnees.get(derniere);
                Instant fin = periode.fin.isAfter(precedente.fin) ? periode.fin : precedente.fin;
                fusionnees.set(derniere, new Intervalle(precedente.debut, fin));
            } else {
                fusionnees.add(periode);
            }
        }
        return List.copyOf(fusionnees);
    }

    /** Les périodes de départ, privées de tout ce que couvrent les retraits. */
    public static List<Intervalle> soustraire(Collection<Intervalle> periodes, Collection<Intervalle> retraits) {
        List<Intervalle> reste = new ArrayList<>(fusionner(periodes));
        for (Intervalle retrait : retraits) {
            reste = reste.stream().flatMap(periode -> periode.moins(retrait).stream()).toList();
        }
        return List.copyOf(reste);
    }

    /** Durée cumulée de périodes qui ne se chevauchent pas. */
    public static Duration total(Collection<Intervalle> periodes) {
        return periodes.stream().map(Intervalle::duree).reduce(Duration.ZERO, Duration::plus);
    }
}
