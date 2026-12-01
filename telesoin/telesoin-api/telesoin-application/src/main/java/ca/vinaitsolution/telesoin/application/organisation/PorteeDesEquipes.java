package ca.vinaitsolution.telesoin.application.organisation;

import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Portée d'équipe d'une permission (FONC-T01, ADR-0007) : ce qu'une personne peut voir quand elle
 * ne tient cette permission que d'un rôle limité à l'équipe.
 *
 * <p>Même règle que le traitement d'une alerte : la personne doit être membre de l'équipe
 * responsable, et l'équipe active. Les équipes sont lues une fois par requête, puis données au
 * dépôt qui filtre en base — une équipe désactivée cesse donc d'ouvrir ses usagers aussitôt.
 */
public class PorteeDesEquipes {

    private final DepotOrganisation organisation;

    public PorteeDesEquipes(DepotOrganisation organisation) {
        this.organisation = organisation;
    }

    /** Portée de lecture de cette permission pour la personne du contexte. */
    public PorteeDeLecture de(ContexteAutorisation contexte, String permission) {
        if (!contexte.estLimiteeALEquipe(permission)) {
            return PorteeDeLecture.toutLEtablissement();
        }
        Set<IdentifiantEquipe> siennes = organisation.equipesDe(contexte, contexte.identifiantUtilisateur())
                .stream()
                .filter(Equipe::estActive)
                .map(Equipe::identifiant)
                .collect(Collectors.toSet());
        return PorteeDeLecture.equipes(siennes);
    }

    /**
     * Refuse une lecture d'une donnée que la portée ne couvre pas — l'adresse d'un dossier saisie à
     * la main ne doit pas ouvrir ce que la liste a caché.
     */
    public void exiger(ContexteAutorisation contexte, String permission,
                       Optional<IdentifiantEquipe> equipeResponsable) {
        if (!de(contexte, permission).couvre(equipeResponsable)) {
            throw new AccesRefuse("refus.application.organisation.usager-releve-equipe-dont-vous-etes-membre",
                    "Cet usager relève d'une équipe dont vous n'êtes pas membre : votre rôle "
                    + "limite cette lecture aux usagers de vos équipes.");
        }
    }
}
