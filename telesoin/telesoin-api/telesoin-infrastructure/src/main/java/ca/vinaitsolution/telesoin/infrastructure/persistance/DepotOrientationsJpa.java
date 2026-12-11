package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des orientations de demandes (critère 2.4, Liquibase 076 et 092; ADR-0229). Une orientation
 * s'insère, puis reçoit sa réponse une fois, sous condition qu'elle soit encore proposée; ses commentaires
 * s'ajoutent, et la base refuse toute autre réécriture.
 */
@Repository
public class DepotOrientationsJpa implements DepotOrientations {

    private final OrientationsDeDemandeRepository orientations;
    private final CommentairesDOrientationRepository commentaires;

    public DepotOrientationsJpa(OrientationsDeDemandeRepository orientations,
                                CommentairesDOrientationRepository commentaires) {
        this.orientations = orientations;
        this.commentaires = commentaires;
    }

    @Override
    @Transactional
    public void proposer(OrientationDeDemande orientation) {
        orientations.save(OrientationDeDemandeJpa.proposee(orientation));
    }

    @Override
    @Transactional
    public boolean repondre(OrientationDeDemande repondue) {
        // Seule une orientation répondue s'inscrit comme telle : une autre est une erreur de programmation.
        OrientationDeDemande.Reponse reponse = repondue.reponseDonnee().orElseThrow();
        return orientations.repondre(new OrientationsDeDemandeRepository.Reponse(repondue.identifiant(),
                repondue.etablissement().code(), reponse.statut().name(), reponse.par(), reponse.le(),
                reponse.motif())) == 1;
    }

    /** Sans orientation visible — absente, ou d'un autre établissement que la base masque —, rien n'est écrit. */
    @Override
    @Transactional
    public void commenter(CommentaireDOrientation commentaire) {
        orientations.findById(commentaire.orientation())
                .ifPresent(orientation -> commentaires.save(orientation.commentaire(commentaire)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OrientationDeDemande> orientation(ContexteAutorisation contexte, UUID identifiant) {
        return orientations.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(OrientationDeDemandeJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrientationDeDemande> deLaDemande(ContexteAutorisation contexte, UUID demande) {
        return enDomaine(orientations.findByEtablissementAndDemandeIdOrderByProposeeADescIdentifiantAsc(
                contexte.etablissement().code(), demande));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrientationDeDemande> enAttente(ContexteAutorisation contexte, PorteeDeLecture portee) {
        return enDomaine(orientations.enAttente(contexte.etablissement().code(), !portee.limiteeAuxEquipes(),
                ClauseInJamaisVide.ouAucune(portee.equipes().stream().map(IdentifiantEquipe::valeur).toList())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrientationDeDemande> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return enDomaine(orientations
                .findByEtablissementAndDestinataireTypeAndDestinatairePartenaireOrderByProposeeADescIdentifiantAsc(
                        contexte.etablissement().code(), Destinataire.Partenaire.TYPE, partenaire));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CommentaireDOrientation> commentaires(ContexteAutorisation contexte, Collection<UUID> orientations) {
        return commentaires.findByEtablissementAndOrientationIdInOrderByEcritAAscIdentifiantAsc(
                        contexte.etablissement().code(), ClauseInJamaisVide.ouAucune(orientations)).stream()
                .map(CommentaireDOrientationJpa::versDomaine).toList();
    }

    private static List<OrientationDeDemande> enDomaine(List<OrientationDeDemandeJpa> lignes) {
        return lignes.stream().map(OrientationDeDemandeJpa::versDomaine).toList();
    }
}
