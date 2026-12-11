package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.ChangementDePriorite;
import ca.vinaitsolution.telesoin.domain.demande.DepotListesDAttente;
import ca.vinaitsolution.telesoin.domain.demande.InscriptionEnListeDAttente;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des listes d'attente par service (critère 2.5, Liquibase 076; ADR-0229). L'inscription porte sa
 * priorité courante et sa sortie; l'historique des priorités ne reçoit que des lignes nouvelles, et la base refuse
 * toute autre écriture.
 */
@Repository
public class DepotListesDAttenteJpa implements DepotListesDAttente {

    /*
     * Équipe qu'aucune inscription ne porte : une portée limitée à aucune équipe ne lit rien, sans liste vide dans
     * « in », que les SGBD n'acceptent pas tous.
     */
    private static final UUID AUCUNE_EQUIPE = new UUID(0L, 0L);

    private final ListesDAttenteRepository inscriptions;
    private final ListesDAttenteRepository.ChangementsDePrioriteRepository changements;

    public DepotListesDAttenteJpa(ListesDAttenteRepository inscriptions,
                                  ListesDAttenteRepository.ChangementsDePrioriteRepository changements) {
        this.inscriptions = inscriptions;
        this.changements = changements;
    }

    @Override
    @Transactional
    public void enregistrer(InscriptionEnListeDAttente inscription) {
        inscriptions.findById(inscription.identifiant()).ifPresentOrElse(
                ligne -> ligne.actualiser(inscription),
                () -> inscriptions.saveAndFlush(InscriptionEnListeDAttenteJpa.de(inscription)));
        ajouterLesChangementsNouveaux(inscription);
    }

    private void ajouterLesChangementsNouveaux(InscriptionEnListeDAttente inscription) {
        Set<UUID> deja = new HashSet<>(changements.identifiantsDe(inscription.identifiant()));
        int rang = changements.dernierRangDe(inscription.identifiant());
        for (ChangementDePriorite changement : inscription.nouveauxChangements()) {
            if (deja.add(changement.identifiant())) {
                rang++;
                changements.save(ChangementDePrioriteJpa.de(inscription, changement, rang));
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InscriptionEnListeDAttente> inscription(ContexteAutorisation contexte, UUID identifiant) {
        return inscriptions.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(InscriptionEnListeDAttenteJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InscriptionEnListeDAttente> activeDe(ContexteAutorisation contexte, UUID demande) {
        return inscriptions.findFirstByEtablissementAndDemandeIdAndSortieAIsNull(contexte.etablissement().code(),
                demande).map(InscriptionEnListeDAttenteJpa::versDomaine);
    }

    /** Rangée par rang de priorité — lu de son attribut —, puis par ancienneté d'inscription. */
    @Override
    @Transactional(readOnly = true)
    public Page<InscriptionEnListeDAttente> liste(ContexteAutorisation contexte, IdentifiantValeur service,
                                                  PorteeDeLecture portee, Pagination pagination) {
        org.springframework.data.domain.Page<InscriptionEnListeDAttenteJpa> page = inscriptions.actives(
                contexte.etablissement().code(), service.valeur(), !portee.limiteeAuxEquipes(), equipes(portee),
                ReferentielsDesDemandes.RANG, PageRequest.of(pagination.numeroPage(), pagination.taillePage()));
        return Page.de(page.map(InscriptionEnListeDAttenteJpa::versDomaine).getContent(), pagination,
                page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChangementDePriorite> historique(ContexteAutorisation contexte, UUID inscription) {
        return changements.findByEtablissementAndInscriptionIdOrderByRangAsc(contexte.etablissement().code(),
                inscription).stream().map(ChangementDePrioriteJpa::versDomaine).toList();
    }

    private static List<UUID> equipes(PorteeDeLecture portee) {
        List<UUID> equipes = portee.equipes().stream().map(IdentifiantEquipe::valeur).toList();
        return equipes.isEmpty() ? List.of(AUCUNE_EQUIPE) : equipes;
    }
}
