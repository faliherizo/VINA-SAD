package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.AvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.DepotAvisAuxComptes;
import ca.vinaitsolution.telesoin.domain.identite.NatureDAvisAuCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des avis aux comptes (US-647, ADR-0244), cloisonné par établissement. */
@Repository
public class DepotAvisAuxComptesJpa implements DepotAvisAuxComptes {

    private final Repositories.AvisAuCompteRepository repository;

    public DepotAvisAuxComptesJpa(Repositories.AvisAuCompteRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(AvisAuCompte avis) {
        AvisAuCompteJpa ligne = new AvisAuCompteJpa();
        ligne.setIdentifiant(avis.identifiant());
        ligne.setEtablissement(avis.etablissement().code());
        ligne.setCompte(avis.compte());
        ligne.setNature(avis.nature().name());
        ligne.setCause(avis.cause());
        ligne.setEmisLe(avis.emisLe());
        ligne.setLuLe(avis.luLe().orElse(null));
        repository.save(ligne);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvisAuCompte> nonLusDe(ContexteAutorisation contexte, String compte) {
        return repository.findByEtablissementAndCompteAndLuLeIsNullOrderByEmisLeAscIdentifiantAsc(
                contexte.etablissement().code(), compte).stream().map(DepotAvisAuxComptesJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AvisAuCompte> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return repository.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(DepotAvisAuxComptesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvisAuCompte> parCause(ContexteAutorisation contexte, UUID cause) {
        return repository.findByEtablissementAndCauseOrderByEmisLeAscIdentifiantAsc(contexte.etablissement().code(),
                cause).stream().map(DepotAvisAuxComptesJpa::versDomaine).toList();
    }

    private static AvisAuCompte versDomaine(AvisAuCompteJpa ligne) {
        return new AvisAuCompte(ligne.getIdentifiant(), new IdentifiantEtablissement(ligne.getEtablissement()),
                ligne.getCompte(), NatureDAvisAuCompte.valueOf(ligne.getNature()), ligne.getCause(), ligne.getEmisLe(),
                Optional.ofNullable(ligne.getLuLe()));
    }
}
