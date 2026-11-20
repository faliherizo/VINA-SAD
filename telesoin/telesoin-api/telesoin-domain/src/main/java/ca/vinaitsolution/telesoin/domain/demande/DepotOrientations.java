package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des orientations de demandes et de leurs commentaires (critère 2.4, ADR-0029). */
public interface DepotOrientations {

    void proposer(OrientationDeDemande orientation);

    /**
     * Inscrit la réponse de l'orientation.
     *
     * @return faux si elle avait déjà reçu une réponse entre la lecture et l'écriture; rien n'est alors
     *         écrit
     */
    boolean repondre(OrientationDeDemande repondue);

    void commenter(CommentaireDOrientation commentaire);

    Optional<OrientationDeDemande> orientation(ContexteAutorisation contexte, UUID identifiant);

    /** Les orientations d'une demande, les plus récentes d'abord. */
    List<OrientationDeDemande> deLaDemande(ContexteAutorisation contexte, UUID demande);

    /**
     * Les orientations sans réponse dont le destinataire est une équipe de la portée — une équipe de la
     * personne, ou toute équipe de l'établissement —, les plus anciennes d'abord. Celles qu'attend un
     * partenaire n'y sont pas : lui seul y répond, depuis son portail.
     */
    List<OrientationDeDemande> enAttente(ContexteAutorisation contexte, PorteeDeLecture portee);

    /** Les orientations adressées à ce partenaire, répondues comprises, les plus récentes d'abord (ADR-0047). */
    List<OrientationDeDemande> duPartenaire(ContexteAutorisation contexte, UUID partenaire);

    /** Les commentaires de ces orientations, dans l'ordre où ils ont été écrits. */
    List<CommentaireDOrientation> commentaires(ContexteAutorisation contexte, Collection<UUID> orientations);
}
