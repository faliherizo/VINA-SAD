package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import ca.vinaitsolution.telesoin.domain.journal.MaillonDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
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

/**
 * Adaptateur de persistance du journal. Les agrégations sont exécutées en base.
 *
 * <p>Chaque entrée est scellée à l'écriture (ADR-0013) : sous le verrou de la tête de chaîne de son
 * établissement, elle prend le rang suivant et l'empreinte de la précédente. Le verrou est par
 * établissement : deux établissements ne s'attendent jamais l'un l'autre.
 */
@Repository
public class DepotJournalJpa implements DepotJournal, ChaineDuJournal {

    private final Repositories.JournalRepository repository;
    private final Repositories.TeteDeChaineRepository tetes;
    private final FonctionDEmpreinte fonction;
    private final CloisonnementDeLaBase cloisonnement;
    private final AmorceDeLaTeteDeChaineJdbc amorce;

    public DepotJournalJpa(Repositories.JournalRepository repository,
                           Repositories.TeteDeChaineRepository tetes, FonctionDEmpreinte fonction,
                           CloisonnementDeLaBase cloisonnement, AmorceDeLaTeteDeChaineJdbc amorce) {
        this.repository = repository;
        this.tetes = tetes;
        this.fonction = fonction;
        this.cloisonnement = cloisonnement;
        this.amorce = amorce;
    }

    /**
     * L'entrée désigne son établissement : elle s'écrit restreinte à lui (critère 13.9, ADR-0090), quel que soit le
     * fil qui la consigne — acte d'un utilisateur, refus d'authentification ou tâche planifiée.
     */
    @Override
    @Transactional
    public void consigner(EntreeJournal entree) {
        cloisonnement.restreindreA(entree.etablissement(), () -> {
            sceller(entree);
            return null;
        });
    }

    private void sceller(EntreeJournal entree) {
        String etablissement = entree.etablissement().code();
        amorce.amorcer(etablissement, Empreinte.origine().valeur());
        TeteDeChaineJpa tete = tetes.verrouiller(etablissement).orElseThrow();
        MaillonDuJournal maillon = new TeteDeChaine(tete.getRang(), new Empreinte(tete.getEmpreinte()))
                .sceller(entree, fonction);
        repository.save(versJpa(maillon));
        tete.setRang(maillon.rang());
        tete.setEmpreinte(maillon.empreinte().valeur());
        // Écrit sous la restriction, et non à la validation de la transaction, qui peut venir après elle.
        repository.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaillonDuJournal> maillons(IdentifiantEtablissement etablissement, long apresLeRang,
                                           int limite) {
        return repository.maillons(etablissement.code(), apresLeRang, PageRequest.of(0, limite)).stream()
                .map(entite -> new MaillonDuJournal(entite.getRang(), versDomaine(entite),
                        new Empreinte(entite.getEmpreintePrecedente()), new Empreinte(entite.getEmpreinte())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TeteDeChaine tete(IdentifiantEtablissement etablissement) {
        return tetes.findById(etablissement.code())
                .map(tete -> new TeteDeChaine(tete.getRang(), new Empreinte(tete.getEmpreinte())))
                .orElseGet(TeteDeChaine::origine);
    }

    @Override
    @Transactional(readOnly = true)
    public long entreesAnterieuresAuScellement(IdentifiantEtablissement etablissement) {
        return repository.compterNonScellees(etablissement.code());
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

    private static EntreeJournalJpa versJpa(MaillonDuJournal maillon) {
        EntreeJournal entree = maillon.entree();
        EntreeJournalJpa entite = new EntreeJournalJpa();
        entite.setRang(maillon.rang());
        entite.setEmpreintePrecedente(maillon.precedente().valeur());
        entite.setEmpreinte(maillon.empreinte().valeur());
        entite.setProvenance(entree.provenanceEventuelle().map(IdentifiantEtablissement::code).orElse(null));
        entite.setPrecision(entree.precisionEventuelle().orElse(null));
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
                entite.isReussi(),
                entite.getProvenance() == null ? null : new IdentifiantEtablissement(entite.getProvenance()),
                entite.getPrecision());
    }
}
