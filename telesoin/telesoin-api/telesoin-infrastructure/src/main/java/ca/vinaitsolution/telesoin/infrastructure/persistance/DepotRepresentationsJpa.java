package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des représentations des usagers (US-646, ADR-0263, Liquibase 394 / 395 / 405). */
@Repository
public class DepotRepresentationsJpa implements DepotRepresentations {

    private final Repositories.RepresentationDeLUsagerRepository repository;

    public DepotRepresentationsJpa(Repositories.RepresentationDeLUsagerRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(Representation representation) {
        repository.saveAndFlush(RepresentationDeLUsagerJpa.de(representation));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Representation> deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return repository.findByEtablissementAndUsagerIdOrderByDesigneeLeDescIdentifiantDesc(
                contexte.etablissement().code(), usager.valeur()).stream()
                .map(RepresentationDeLUsagerJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Representation> enAttenteDeLInvitation(ContexteAutorisation contexte, UUID invitation) {
        return repository.findFirstByEtablissementAndInvitationIdAndCompteIsNullAndMotifDeFinIsNull(
                contexte.etablissement().code(), invitation).map(RepresentationDeLUsagerJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Representation> enVigueur(ContexteAutorisation contexte) {
        return repository.findByEtablissementAndMotifDeFinIsNullOrderByDesigneeLeAscIdentifiantAsc(
                contexte.etablissement().code()).stream().map(RepresentationDeLUsagerJpa::versDomaine).toList();
    }
}
