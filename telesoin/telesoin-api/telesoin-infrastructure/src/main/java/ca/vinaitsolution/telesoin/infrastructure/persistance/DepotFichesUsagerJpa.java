package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.CriteresDeRecherche;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des fiches SAD des usagers (critères 3.2 et 3.3, Liquibase 073; ADR-0229).
 *
 * <p>Une révision s'écrit d'un bloc, dans une transaction : l'en-tête de la fiche sous condition de sa version (verrou
 * optimiste, {@link FicheUsagerJpa}), ses listes remplacées, et la modification ajoutée à l'historique. Les listes se
 * remplacent en entier — adresses, personnes, identifiants n'ont pas d'identité propre hors de la fiche — et leur état
 * précédent reste lisible, en clair, à l'historique.
 */
@Repository
public class DepotFichesUsagerJpa implements DepotFichesUsager {

    private final FichesUsagerRepository fiches;
    private final AdressesDesFichesRepository adresses;
    private final PersonnesRessourcesDesFichesRepository personnes;
    private final IdentifiantsSourcesDesFichesRepository identifiants;
    private final DepotHistoriqueDeLaFicheJpa historique;
    private final RechercheDesUsagersJpa recherche;

    public DepotFichesUsagerJpa(FichesUsagerRepository fiches, AdressesDesFichesRepository adresses,
                                PersonnesRessourcesDesFichesRepository personnes,
                                IdentifiantsSourcesDesFichesRepository identifiants,
                                DepotHistoriqueDeLaFicheJpa historique, EntityManager entites) {
        this.fiches = fiches;
        this.adresses = adresses;
        this.personnes = personnes;
        this.identifiants = identifiants;
        this.historique = historique;
        this.recherche = new RechercheDesUsagersJpa(entites);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FicheUsager> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return deCes(contexte, List.of(usager)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FicheUsager> deCes(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers) {
        if (usagers.isEmpty()) {
            return List.of();
        }
        String etablissement = contexte.etablissement().code();
        List<UUID> vises = usagers.stream().map(IdentifiantUsager::valeur).toList();
        var adressesLues = parUsager(adresses.findByEtablissementAndUsagerIdInOrderByRangAsc(etablissement, vises),
                AdresseDeLaFicheJpa::usager, AdresseDeLaFicheJpa::versDomaine);
        var personnesLues = parUsager(personnes.findByEtablissementAndUsagerIdInOrderByRangAsc(etablissement, vises),
                PersonneRessourceDeLaFicheJpa::usager, PersonneRessourceDeLaFicheJpa::versDomaine);
        var sourcesLues = parUsager(identifiants.findByEtablissementAndUsagerIdInOrderByRangAsc(etablissement, vises),
                IdentifiantSourceDeLaFicheJpa::usager, IdentifiantSourceDeLaFicheJpa::versDomaine);
        return fiches.findByEtablissementAndUsagerIdIn(etablissement, vises).stream()
                .map(fiche -> fiche.versDomaine(adressesLues.getOrDefault(fiche.usager(), List.of()),
                        personnesLues.getOrDefault(fiche.usager(), List.of()),
                        sourcesLues.getOrDefault(fiche.usager(), List.of())))
                .toList();
    }

    @Override
    @Transactional
    public void enregistrer(FicheUsager.Revision revision) {
        FicheUsager fiche = revision.fiche();
        if (fiche.version() == 1) {
            creer(fiche);
        } else {
            reviser(fiche);
        }
        remplacerLesListes(fiche);
        historique.ajouter(revision.modification());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IdentifiantUsager> porteurDuNumeroDeDossier(ContexteAutorisation contexte, String numeroDeDossier) {
        return premier(fiches.porteursDuNumero(contexte.etablissement().code(), numeroDeDossier));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IdentifiantUsager> porteurDeLIdentifiant(ContexteAutorisation contexte,
                                                             IdentifiantSource identifiant) {
        return premier(identifiants.porteurs(contexte.etablissement().code(),
                identifiant.systeme().valeur(), identifiant.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IdentifiantUsager> rechercher(ContexteAutorisation contexte, CriteresDeRecherche criteres,
                                              Pagination pagination) {
        return recherche.rechercher(contexte.etablissement(), criteres, pagination);
    }

    // ------------------------------------------------------------------------------ Écriture

    private void creer(FicheUsager fiche) {
        try {
            fiches.saveAndFlush(FicheUsagerJpa.de(fiche));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw modifieeEntreTemps();
        }
    }

    private void reviser(FicheUsager fiche) {
        FicheUsagerJpa enBase = fiches.findByUsagerIdAndEtablissement(fiche.usager().valeur(),
                fiche.etablissement().code()).filter(ligne -> ligne.precede(fiche))
                .orElseThrow(DepotFichesUsagerJpa::modifieeEntreTemps);
        enBase.reviser(fiche);
        try {
            fiches.saveAndFlush(enBase);
        } catch (OptimisticLockingFailureException concurrente) {
            throw modifieeEntreTemps();
        }
    }

    /*
     * Les lignes effacées partent avant que leurs remplaçantes, de même clé, n'entrent : Hibernate insère avant
     * d'effacer quand il vide en une fois.
     */
    private void remplacerLesListes(FicheUsager fiche) {
        String etablissement = fiche.etablissement().code();
        UUID usager = fiche.usager().valeur();
        adresses.deleteAll(adresses.findByEtablissementAndUsagerId(etablissement, usager));
        personnes.deleteAll(personnes.findByEtablissementAndUsagerId(etablissement, usager));
        identifiants.deleteAll(identifiants.findByEtablissementAndUsagerId(etablissement, usager));
        fiches.flush();
        ContenuDeLaFiche contenu = fiche.contenu();
        adresses.saveAll(rangees(contenu.adresses().size(),
                rang -> AdresseDeLaFicheJpa.de(fiche, rang, contenu.adresses().get(rang - 1))));
        personnes.saveAll(rangees(contenu.personnesRessources().size(),
                rang -> PersonneRessourceDeLaFicheJpa.de(fiche, rang, contenu.personnesRessources().get(rang - 1))));
        identifiants.saveAll(rangees(contenu.identifiantsSources().size(),
                rang -> IdentifiantSourceDeLaFicheJpa.de(fiche, rang, contenu.identifiantsSources().get(rang - 1))));
    }

    private static <T> List<T> rangees(int nombre, Function<Integer, T> aRang) {
        return IntStream.rangeClosed(1, nombre).boxed().map(aRang).toList();
    }

    private static RegleMetierViolee modifieeEntreTemps() {
        return new RegleMetierViolee("refus.infrastructure.persistance.fiche-modifiee-entre-temps",
                "La fiche a été modifiée par quelqu'un d'autre depuis son ouverture : rechargez-la avant "
                        + "d'enregistrer.");
    }

    // ------------------------------------------------------------------------------- Lecture

    private static <L, T> Map<UUID, List<T>> parUsager(List<L> lues, Function<L, UUID> usager,
                                                      Function<L, T> versDomaine) {
        return lues.stream().collect(Collectors.groupingBy(usager,
                Collectors.mapping(versDomaine, Collectors.toList())));
    }

    private static Optional<IdentifiantUsager> premier(List<UUID> trouves) {
        return trouves.stream().findFirst().map(IdentifiantUsager::new);
    }
}
