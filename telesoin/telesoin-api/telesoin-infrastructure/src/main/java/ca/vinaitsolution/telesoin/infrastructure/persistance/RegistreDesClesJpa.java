package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Registre du cycle de vie des clés (Devis 16.10, ADR-0060, Liquibase 104; ADR-0229), en ajout seul. */
@Repository
public class RegistreDesClesJpa implements RegistreDesCles {

    private final EvenementsDeClesRepository evenements;

    public RegistreDesClesJpa(EvenementsDeClesRepository evenements) {
        this.evenements = evenements;
    }

    @Override
    @Transactional
    public void consigner(EvenementDeCle evenement) {
        evenements.save(EvenementDeCleJpa.de(evenement));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvenementDeCle> historique(IdentifiantEtablissement etablissement) {
        return evenements.findByEtablissementOrderByLeAscIdentifiantAsc(etablissement.code()).stream()
                .map(EvenementDeCleJpa::versDomaine).toList();
    }
}
