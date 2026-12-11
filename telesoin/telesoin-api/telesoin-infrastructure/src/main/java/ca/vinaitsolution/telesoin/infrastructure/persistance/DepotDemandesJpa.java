package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.CategorieDeFile;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des demandes de services (critères 2.1 à 2.3, Liquibase 076; ADR-0229). La demande se met à jour sur
 * place; son historique ne reçoit que des lignes nouvelles, et la base refuse toute autre écriture. La file et ses
 * compteurs se filtrent et se comptent en base.
 */
@Repository
public class DepotDemandesJpa implements DepotDemandes {

    private final DemandesDeServiceRepository demandes;
    private final EvenementsDeDemandeRepository evenements;

    public DepotDemandesJpa(DemandesDeServiceRepository demandes, EvenementsDeDemandeRepository evenements) {
        this.demandes = demandes;
        this.evenements = evenements;
    }

    @Override
    @Transactional
    public void enregistrer(DemandeDeService demande) {
        demandes.findByIdentifiantAndEtablissement(demande.identifiant(), demande.etablissement().code())
                .ifPresentOrElse(ligne -> ligne.actualiser(demande),
                        () -> demandes.saveAndFlush(DemandeDeServiceJpa.de(demande)));
        ajouterLesEvenementsNouveaux(demande);
    }

    private void ajouterLesEvenementsNouveaux(DemandeDeService demande) {
        Set<UUID> deja = new HashSet<>(evenements.identifiantsDe(demande.identifiant()));
        int rang = evenements.dernierRangDe(demande.identifiant());
        for (EvenementDeDemande evenement : demande.nouveauxEvenements()) {
            if (deja.add(evenement.identifiant())) {
                rang++;
                evenements.save(EvenementDeDemandeJpa.de(demande, evenement, rang));
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DemandeDeService> demande(ContexteAutorisation contexte, UUID identifiant) {
        return demandes.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(DemandeDeServiceJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvenementDeDemande> historique(ContexteAutorisation contexte, UUID demande) {
        return evenements.findByEtablissementAndDemandeIdOrderByRangAsc(contexte.etablissement().code(), demande)
                .stream().map(EvenementDeDemandeJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeDeService> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return demandes.findByEtablissementAndUsagerIdOrderByRecueADescIdentifiantAsc(contexte.etablissement().code(),
                usager.valeur()).stream().map(DemandeDeServiceJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DemandeDeService> file(ContexteAutorisation contexte, Critere critere, PorteeDeLecture portee,
                                       Pagination pagination) {
        DemandesDeServiceRepository.FiltreDeLaFile filtre = filtre(contexte, critere.lecture(), portee,
                critere.categorie()).dans(critere.service().map(IdentifiantValeur::valeur), critere.territoire());
        org.springframework.data.domain.Page<DemandeDeServiceJpa> page = demandes.file(filtre,
                ReferentielsDesDemandes.RANG, PageRequest.of(pagination.numeroPage(), pagination.taillePage()));
        return Page.de(page.map(DemandeDeServiceJpa::versDomaine).getContent(), pagination, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<CategorieDeFile, Long> compteurs(ContexteAutorisation contexte, Lecture lecture, PorteeDeLecture portee) {
        Map<CategorieDeFile, Long> compteurs = new EnumMap<>(CategorieDeFile.class);
        for (CategorieDeFile categorie : CategorieDeFile.values()) {
            compteurs.put(categorie, demandes.compter(filtre(contexte, lecture, portee, categorie)
                    .dans(Optional.empty(), Optional.empty())));
        }
        return compteurs;
    }

    private static Filtre filtre(ContexteAutorisation contexte, Lecture lecture, PorteeDeLecture portee,
                                 CategorieDeFile categorie) {
        return new Filtre(contexte.etablissement().code(), portee, categorie, lecture);
    }

    /** Ce que la file et ses compteurs ont en commun, avant le service et le territoire qu'elle seule nomme. */
    private record Filtre(String etablissement, PorteeDeLecture portee, CategorieDeFile categorie, Lecture lecture) {

        DemandesDeServiceRepository.FiltreDeLaFile dans(Optional<UUID> service, Optional<String> territoire) {
            return new DemandesDeServiceRepository.FiltreDeLaFile(etablissement, !portee.limiteeAuxEquipes(),
                    ClauseInJamaisVide.ouAucune(portee.equipes().stream().map(IdentifiantEquipe::valeur).toList()),
                    categorie.name(), ClauseInJamaisVide.ouAucune(lecture.prioritesUrgentes().stream()
                            .map(IdentifiantValeur::valeur).toList()), lecture.maintenant(), service, territoire);
        }
    }
}
