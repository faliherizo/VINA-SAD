package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotInaptitudes;
import ca.vinaitsolution.telesoin.domain.usager.InaptitudeDeLUsager;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des inaptitudes consignées aux fiches (US-646, ADR-0263, Liquibase 394 / 395 / 405). */
@Repository
public class DepotInaptitudesJpa implements DepotInaptitudes {

    private final Repositories.InaptitudeDeLUsagerRepository repository;

    public DepotInaptitudesJpa(Repositories.InaptitudeDeLUsagerRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(InaptitudeDeLUsager inaptitude) {
        repository.saveAndFlush(InaptitudeDeLUsagerJpa.de(inaptitude));
    }

    @Override
    @Transactional(readOnly = true)
    public List<InaptitudeDeLUsager> deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return repository.findByEtablissementAndUsagerIdOrderByConsigneeLeDescIdentifiantDesc(
                contexte.etablissement().code(), usager.valeur()).stream()
                .map(InaptitudeDeLUsagerJpa::versDomaine).toList();
    }
}
