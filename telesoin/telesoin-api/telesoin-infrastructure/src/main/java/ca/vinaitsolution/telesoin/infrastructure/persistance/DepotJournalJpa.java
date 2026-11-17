package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance du journal. Les agrégations sont exécutées en base. */
@Repository
public class DepotJournalJpa implements DepotJournal {

    private final Repositories.JournalRepository repository;

    public DepotJournalJpa(Repositories.JournalRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void consigner(EntreeJournal entree) {
        repository.save(versJpa(entree));
    }

    @Override
    @Transactional(readOnly = true)
    public long compterAuteursActifs(ContexteAutorisation contexte, Instant depuis, Instant jusqua) {
        return repository.compterAuteursActifs(contexte.etablissement().code(), actesCliniques(),
                depuis, jusqua);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<ActeJournalise, Long> repartitionParActe(ContexteAutorisation contexte, Instant depuis,
                                                        Instant jusqua) {
        Map<ActeJournalise, Long> repartition = new EnumMap<>(ActeJournalise.class);
        repository.repartitionParActe(contexte.etablissement().code(), depuis, jusqua)
                .forEach(ligne -> repartition.put((ActeJournalise) ligne[0], (Long) ligne[1]));
        return repartition;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompteurAuteur> actesParAuteur(ContexteAutorisation contexte, Instant depuis,
                                               Instant jusqua, int limite) {
        return repository.actesParAuteur(contexte.etablissement().code(), actesCliniques(), depuis,
                        jusqua, PageRequest.of(0, limite))
                .stream()
                .map(ligne -> new CompteurAuteur((String) ligne[0], (Long) ligne[1], (Long) ligne[2]))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EntreeJournal> consulter(ContexteAutorisation contexte, Instant depuis, Instant jusqua,
                                         Pagination pagination) {
        var resultat = repository.consulter(contexte.etablissement().code(), depuis, jusqua,
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));

        return Page.de(resultat.getContent().stream().map(DepotJournalJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    /** Sous-ensemble d'actes définissant l'activité clinique — calculé depuis l'énumération. */
    private static Set<ActeJournalise> actesCliniques() {
        return Arrays.stream(ActeJournalise.values())
                .filter(ActeJournalise::estClinique)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static EntreeJournalJpa versJpa(EntreeJournal entree) {
        EntreeJournalJpa entite = new EntreeJournalJpa();
        entite.setId(entree.identifiant());
        entite.setEtablissement(entree.etablissement().code());
        entite.setAuteur(entree.auteur());
        entite.setRolesAuteur(entree.rolesDeLAuteur().stream().map(Role::name)
                .collect(Collectors.joining(",")));
        entite.setActe(entree.acte());
        entite.setUsagerId(entree.usagerEventuel().map(IdentifiantUsager::valeur).orElse(null));
        entite.setSurvenuA(entree.survenuA());
        entite.setDureeMillisecondes(entree.dureeMillisecondes());
        entite.setReussi(entree.reussi());
        return entite;
    }

    private static EntreeJournal versDomaine(EntreeJournalJpa entite) {
        Set<Role> roles = entite.getRolesAuteur() == null || entite.getRolesAuteur().isBlank()
                ? Set.of()
                : Arrays.stream(entite.getRolesAuteur().split(","))
                        .map(String::trim)
                        .filter(valeur -> !valeur.isEmpty())
                        .map(Role::valueOf)
                        .collect(Collectors.toSet());

        return new EntreeJournal(
                entite.getId(),
                new IdentifiantEtablissement(entite.getEtablissement()),
                entite.getAuteur(),
                roles,
                entite.getActe(),
                entite.getUsagerId() == null ? null : new IdentifiantUsager(entite.getUsagerId()),
                entite.getSurvenuA(),
                entite.getDureeMillisecondes(),
                entite.isReussi());
    }
}
