package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interpretation.ConsentementALAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotConsentementsDAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance des décisions de consentement à l'aide automatisée. */
@Repository
public class DepotConsentementsDAideJpa implements DepotConsentementsDAideAutomatisee {

    private final Repositories.ConsentementAideRepository repository;

    public DepotConsentementsDAideJpa(Repositories.ConsentementAideRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(ConsentementALAideAutomatisee consentement) {
        ConsentementAideJpa jpa = new ConsentementAideJpa();
        jpa.setUsagerId(consentement.usager().valeur());
        jpa.setEtablissement(consentement.etablissement().code());
        jpa.setAccorde(consentement.accorde());
        jpa.setRedacteurDistantAutorise(consentement.autoriseLeRedacteurDistant());
        jpa.setDecideA(consentement.decideA());
        jpa.setRecueilliPar(consentement.recueilliPar());
        jpa.setNote(consentement.note());
        repository.save(jpa);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConsentementALAideAutomatisee> pour(ContexteAutorisation contexte,
                                                        IdentifiantUsager usager) {
        return repository.findByUsagerIdAndEtablissement(usager.valeur(),
                        contexte.etablissement().code())
                .map(jpa -> new ConsentementALAideAutomatisee(
                        new IdentifiantUsager(jpa.getUsagerId()),
                        new IdentifiantEtablissement(jpa.getEtablissement()),
                        jpa.isAccorde(),
                        jpa.isRedacteurDistantAutorise(),
                        jpa.getDecideA(),
                        jpa.getRecueilliPar(),
                        jpa.getNote()));
    }
}
