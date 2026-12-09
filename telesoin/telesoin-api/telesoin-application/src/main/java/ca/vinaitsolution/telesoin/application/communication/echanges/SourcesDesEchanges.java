package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.EntrepotDesPiecesDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PartenairesDesEchanges;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import java.time.Clock;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Ce dont les échanges entre intervenants ont besoin (ADR-0182), regroupé : leurs dépôts, l'annuaire où se lisent les
 * équipes, les comptes et les partenaires admissibles, le stockage des pièces, l'horloge et les identifiants.
 */
public record SourcesDesEchanges(Depots depots, Annuaire annuaire, Pieces pieces, Temps temps) {

    /** Les fils et leurs messages; les appels lancés depuis eux. */
    public record Depots(DepotEchanges echanges, DepotAppelsDeFil appels) {
    }

    /**
     * Les équipes (membres des groupes d'équipe), les comptes de l'établissement, ceux d'entre eux qui peuvent
     * échanger, les partenaires admissibles.
     */
    public record Annuaire(DepotOrganisation organisation, DepotComptes comptes, ParticipantsDesEchanges participants,
                           PartenairesDesEchanges partenaires) {
    }

    /** L'entrepôt des contenus, le chiffrement par établissement, et l'antivirus passé avant toute écriture. */
    public record Pieces(EntrepotDesPiecesDEchange entrepot, ChiffrementDesDonnees chiffrement,
                         ControleAntivirus antivirus) {
    }

    /** L'horloge et la source des identifiants, injectées pour des essais déterministes. */
    public record Temps(Clock horloge, Supplier<UUID> identifiants) {
    }
}
