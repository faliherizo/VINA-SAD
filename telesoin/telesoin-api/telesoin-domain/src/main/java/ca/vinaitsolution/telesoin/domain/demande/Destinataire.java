package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * À qui une demande est orientée (critère 2.4, ADR-0029).
 *
 * <p>Une seule forme aujourd'hui : une équipe de l'établissement. Le partenaire autorisé (organisme
 * communautaire, entreprise d'économie sociale) viendra avec le lot des partenaires : il s'ajoutera ici
 * comme une autre forme, avec sa colonne en base, sans toucher à l'orientation ni à son suivi — d'où
 * l'interface scellée plutôt qu'un identifiant d'équipe passé partout.
 */
public sealed interface Destinataire permits Destinataire.Equipe {

    /** Nature du destinataire, telle que la base la retient. */
    String type();

    /** Une équipe de l'établissement, qui répond par ses membres. */
    record Equipe(IdentifiantEquipe equipe) implements Destinataire {

        public static final String TYPE = "EQUIPE";

        public Equipe {
            if (equipe == null) {
                throw new RegleMetierViolee("Une orientation vers une équipe la nomme.");
            }
        }

        @Override
        public String type() {
            return TYPE;
        }
    }
}
