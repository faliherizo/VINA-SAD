package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.FenetreDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.HorairesPlanifies;
import ca.vinaitsolution.telesoin.domain.planification.PageDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie;
import ca.vinaitsolution.telesoin.domain.planification.TacheAssociee;
import ca.vinaitsolution.telesoin.domain.planification.TachesAssociees;
import ca.vinaitsolution.telesoin.domain.planification.TrancheDeRendezVous;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Doubles en mémoire des ports du relevé des horaires (critère 17.6; ADR-0230), au même contrat que leurs adaptateurs
 * JPA : l'établissement du contexte seul, le jour dans la fenêtre, l'ordre total par début puis identifiant, les
 * tâches par échéance.
 */
public final class ReleveEnMemoire {

    private ReleveEnMemoire() {
    }

    /** Les rendez-vous, chacun rangé sous son établissement. */
    public static final class Horaires implements HorairesPlanifies {

        private final List<Map.Entry<IdentifiantEtablissement, RendezVousPlanifie>> rendezVous = new ArrayList<>();

        public void ajouter(IdentifiantEtablissement etablissement, RendezVousPlanifie unRendezVous) {
            rendezVous.add(Map.entry(etablissement, unRendezVous));
        }

        @Override
        public TrancheDeRendezVous tranche(ContexteAutorisation contexte, FenetreDeReleve fenetre, PageDeReleve page) {
            List<RendezVousPlanifie> retenus = rendezVous.stream()
                    .filter(entree -> entree.getKey().equals(contexte.etablissement())).map(Map.Entry::getValue)
                    .filter(un -> !un.jour().isBefore(fenetre.du()) && !un.jour().isAfter(fenetre.au()))
                    .sorted(Comparator.comparing(RendezVousPlanifie::debut)
                            .thenComparing(RendezVousPlanifie::identifiant))
                    .toList();
            return new TrancheDeRendezVous(retenus.stream().skip(page.premier()).limit(page.taille()).toList(),
                    retenus.size());
        }
    }

    /** Les tâches ouvertes, chacune rangée sous son établissement. */
    public static final class Taches implements TachesAssociees {

        private final List<Map.Entry<IdentifiantEtablissement, TacheAssociee>> taches = new ArrayList<>();

        public void ajouter(IdentifiantEtablissement etablissement, TacheAssociee tache) {
            taches.add(Map.entry(etablissement, tache));
        }

        @Override
        public List<TacheAssociee> ouvertesDe(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers) {
            return taches.stream().filter(entree -> entree.getKey().equals(contexte.etablissement()))
                    .map(Map.Entry::getValue).filter(tache -> usagers.contains(tache.usager()))
                    .sorted(Comparator.comparing(TacheAssociee::echeance)).toList();
        }
    }
}
