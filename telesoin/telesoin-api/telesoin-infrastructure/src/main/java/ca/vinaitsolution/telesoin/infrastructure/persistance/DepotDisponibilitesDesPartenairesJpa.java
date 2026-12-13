package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Disponibilités déclarées par les partenaires (critère 8.4; ADR-0077, Liquibase 119; ADR-0229), en ajout seul. */
@Repository
public class DepotDisponibilitesDesPartenairesJpa implements DepotDisponibilitesDesPartenaires {

    private final DisponibilitesDesPartenairesRepository disponibilites;

    public DepotDisponibilitesDesPartenairesJpa(DisponibilitesDesPartenairesRepository disponibilites) {
        this.disponibilites = disponibilites;
    }

    @Override
    @Transactional
    public void ajouter(DisponibiliteDuPartenaire une) {
        disponibilites.saveAndFlush(DisponibiliteDuPartenaireJpa.de(une));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DisponibiliteDuPartenaire> depuis(ContexteAutorisation contexte, UUID partenaire, LocalDate jour) {
        return disponibilites.depuis(
                contexte.etablissement().code(), partenaire, jour).stream()
                .map(DisponibiliteDuPartenaireJpa::versDomaine).toList();
    }
}
