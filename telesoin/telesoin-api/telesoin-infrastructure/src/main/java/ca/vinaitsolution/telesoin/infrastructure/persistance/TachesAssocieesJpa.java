package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.TacheAssociee;
import ca.vinaitsolution.telesoin.domain.planification.TachesAssociees;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des tâches que reprend le relevé des horaires (critère 17.6; ADR-0229, ADR-0230) : les tâches de
 * suivi encore ouvertes — à faire ou en cours — des usagers d'une page, dans l'établissement du contexte.
 */
@Repository
public class TachesAssocieesJpa implements TachesAssociees {

    private static final Set<EtatTache> OUVERTES = EnumSet.of(EtatTache.A_FAIRE, EtatTache.EN_COURS);

    private final TachesAssocieesRepository taches;

    public TachesAssocieesJpa(TachesAssocieesRepository taches) {
        this.taches = taches;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TacheAssociee> ouvertesDe(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers) {
        String etablissement = contexte.etablissement().code();
        return ParLots.lire(usagers.stream().map(IdentifiantUsager::valeur).toList(),
                        lot -> taches.deCesUsagers(etablissement, lot, OUVERTES)).stream()
                .sorted(Comparator.comparing(TacheJpa::getEcheance).thenComparing(TacheJpa::getIdentifiant))
                .map(tache -> new TacheAssociee(tache.getIdentifiant(), new IdentifiantUsager(tache.getUsagerId()),
                        tache.getLibelle(), tache.getEcheance(), tache.getEtat().name(),
                        Optional.ofNullable(tache.getAssigneA())))
                .toList();
    }
}
