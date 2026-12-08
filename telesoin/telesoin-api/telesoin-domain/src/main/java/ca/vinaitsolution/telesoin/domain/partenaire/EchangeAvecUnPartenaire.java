package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Une ligne de l'historique des échanges avec un partenaire sur une demande (critères 8.2 et 8.4, addenda 2, Q21,
 * US-599) : quand, quoi, qui et de quel côté. Elle ne se consigne pas : elle se lit dans les faits que gardent déjà,
 * en ajout seul, les orientations, les mandats, les messages, les signalements et les pièces.
 *
 * @param equipe   l'équipe de l'établissement qui porte l'échange : celle qui a orienté la demande et suit le mandat
 * @param mandat   le mandat sur lequel l'échange a eu lieu; aucun pour une orientation et ses commentaires
 * @param contenu  le texte, le motif ou le titre de la pièce; aucun quand le fait n'en porte pas ou qu'il est caché
 */
public record EchangeAvecUnPartenaire(Instant le, NatureDEchange nature, String auteur, CoteDeLEchange cote,
                                      UUID partenaire, IdentifiantEquipe equipe, Optional<UUID> mandat,
                                      Optional<String> contenu) {

    public EchangeAvecUnPartenaire {
        mandat = mandat == null ? Optional.empty() : mandat;
        contenu = contenu == null ? Optional.empty() : contenu.filter(texte -> !texte.isBlank());
        if (le == null || nature == null || auteur == null || auteur.isBlank() || cote == null || partenaire == null
                || equipe == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.echange-dit-quand-quoi-qui-quel-cote",
                    "Un échange avec un partenaire dit quand, quoi, qui, de quel côté, avec quel partenaire et "
                    + "pour quelle équipe.");
        }
    }

    /** Le même échange, son contenu caché : la ligne reste, pour dire qu'il a eu lieu. */
    public EchangeAvecUnPartenaire sansContenu() {
        return new EchangeAvecUnPartenaire(le, nature, auteur, cote, partenaire, equipe, mandat, Optional.empty());
    }
}
