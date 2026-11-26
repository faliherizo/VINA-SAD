package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.UUID;

/**
 * À qui une demande est orientée (critère 2.4, ADR-0029).
 *
 * <p>Deux formes : une équipe de l'établissement, ou un partenaire autorisé du répertoire (lot I,
 * ADR-0047), chacune avec sa colonne en base. Le suivi de l'orientation est le même; seule l'acceptation
 * diffère — l'équipe reçoit la demande, le partenaire en reçoit un mandat.
 */
public sealed interface Destinataire permits Destinataire.Equipe, Destinataire.Partenaire {

    /** Nature du destinataire, telle que la base la retient. */
    String type();

    /** Une équipe de l'établissement, qui répond par ses membres. */
    record Equipe(IdentifiantEquipe equipe) implements Destinataire {

        public static final String TYPE = "EQUIPE";

        public Equipe {
            if (equipe == null) {
                throw new RegleMetierViolee("refus.domaine.demande.orientation-vers-equipe-nomme",
                        "Une orientation vers une équipe la nomme.");
            }
        }

        @Override
        public String type() {
            return TYPE;
        }
    }

    /**
     * Un partenaire autorisé du répertoire (critère 2.4, ADR-0047), qui répond depuis son portail. Le module
     * des demandes n'en connaît que l'identifiant : le répertoire appartient au module des partenaires.
     */
    record Partenaire(UUID partenaire) implements Destinataire {

        public static final String TYPE = "PARTENAIRE";

        public Partenaire {
            if (partenaire == null) {
                throw new RegleMetierViolee("refus.domaine.demande.orientation-vers-partenaire-nomme",
                        "Une orientation vers un partenaire le nomme.");
            }
        }

        @Override
        public String type() {
            return TYPE;
        }
    }
}
