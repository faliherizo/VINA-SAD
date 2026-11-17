package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur du registre des établissements. */
@Repository
@Transactional
public class DepotEtablissementsJpa implements DepotEtablissements {

    private final Repositories.EtablissementRepository repository;

    public DepotEtablissementsJpa(Repositories.EtablissementRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Etablissement> tous() {
        return repository.findAllByOrderByNomAsc().stream()
                .map(DepotEtablissementsJpa::versDomaine)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
        return repository.findById(identifiant.code()).map(DepotEtablissementsJpa::versDomaine);
    }

    @Override
    public void enregistrer(Etablissement etablissement) {
        EtablissementJpa jpa = repository.findById(etablissement.identifiant().code())
                .orElseGet(EtablissementJpa::new);
        jpa.setCode(etablissement.identifiant().code());
        jpa.setNom(etablissement.nom());
        jpa.setEtat(etablissement.etat().name());
        jpa.setInscritA(etablissement.inscritA());
        jpa.setInscritPar(etablissement.inscritPar());
        repository.save(jpa);
    }

    private static Etablissement versDomaine(EtablissementJpa jpa) {
        return new Etablissement(new IdentifiantEtablissement(jpa.getCode()), jpa.getNom(),
                EtatDuTenant.valueOf(jpa.getEtat()), jpa.getInscritA(), jpa.getInscritPar());
    }
}
