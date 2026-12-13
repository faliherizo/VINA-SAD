package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des suspensions de comptes (US-647, US-645, ADR-0244), cloisonné par établissement. */
@Repository
public class DepotSuspensionsDeComptesJpa implements DepotSuspensionsDeComptes {

    private final Repositories.SuspensionDeCompteRepository repository;

    public DepotSuspensionsDeComptesJpa(Repositories.SuspensionDeCompteRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(SuspensionDeCompte suspension) {
        SuspensionDeCompteJpa ligne = new SuspensionDeCompteJpa();
        ligne.setIdentifiant(suspension.identifiant());
        ligne.setEtablissement(suspension.etablissement().code());
        ligne.setCompte(suspension.compte());
        ligne.setMotif(suspension.motif().name());
        ligne.setCause(suspension.cause());
        ligne.setSuspendueLe(suspension.suspendueLe());
        ligne.setLeveeLe(suspension.leveeLe().orElse(null));
        repository.save(ligne);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SuspensionDeCompte> parCause(ContexteAutorisation contexte, UUID cause) {
        return repository.findByEtablissementAndCauseOrderBySuspendueLeAscIdentifiantAsc(
                contexte.etablissement().code(), cause).stream().map(DepotSuspensionsDeComptesJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SuspensionDeCompte> enVigueurDuCompte(ContexteAutorisation contexte, String compte) {
        return repository.findByEtablissementAndCompteAndLeveeLeIsNullOrderBySuspendueLeDescIdentifiantAsc(
                contexte.etablissement().code(), compte).stream().map(DepotSuspensionsDeComptesJpa::versDomaine)
                .toList();
    }

    private static SuspensionDeCompte versDomaine(SuspensionDeCompteJpa ligne) {
        return new SuspensionDeCompte(ligne.getIdentifiant(), new IdentifiantEtablissement(ligne.getEtablissement()),
                ligne.getCompte(), MotifDeSuspension.valueOf(ligne.getMotif()), ligne.getCause(),
                ligne.getSuspendueLe(), Optional.ofNullable(ligne.getLeveeLe()));
    }
}
