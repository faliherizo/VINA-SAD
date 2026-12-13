package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseNonAboutie;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.Optional;

/**
 * L'avis par courriel au titulaire d'un compte suspendu par une fusion de dossiers (US-647, ADR-0244) : par la
 * messagerie des invitations (US-644), au seul courriel inscrit à la fiche, sans donnée clinique ni nom de l'autre
 * dossier. Ce compte ne se connecte plus : l'avis à l'écran ne l'atteindrait pas.
 *
 * <p>L'avis informe; il ne décide de rien. Sans courriel à la fiche, sans relais ou sans adresse publique, il ne part
 * pas, et la fusion n'en est pas empêchée : le journal le dit, et l'équipe avise autrement.
 */
public class AvisDeFusionParCourriel {

    private final MessagerieDesInvitations messagerie;
    private final AdresseDActivation adresse;
    private final ExpediteurDesInvitations expediteur;

    public AvisDeFusionParCourriel(MessagerieDesInvitations messagerie, AdresseDActivation adresse,
                                   ExpediteurDesInvitations expediteur) {
        if (messagerie.canal() != CanalDeRemise.COURRIEL) {
            throw new IllegalArgumentException("L'avis de fusion ne part que par courriel.");
        }
        this.messagerie = messagerie;
        this.adresse = adresse;
        this.expediteur = expediteur;
    }

    /** Vrai si l'avis est parti au courriel de la fiche. */
    public boolean aviserDeLaSuspension(IdentifiantEtablissement etablissement, Usager fiche) {
        Optional<String> destinataire = fiche.courriel().map(String::strip).filter(courriel -> !courriel.isEmpty());
        if (destinataire.isEmpty() || !messagerie.estDisponible() || !adresse.estConfiguree()) {
            return false;
        }
        try {
            messagerie.remettre(new MessageDInvitation(destinataire.get(), LangueDeLInvitation.FRANCAIS,
                    PartDeLInvitation.AVIS_DE_FUSION, adresse.connexion(), expediteur.de(etablissement)));
            return true;
        } catch (RemiseNonAboutie | CanalDeRemiseIndisponible nonRemis) {
            return false;
        }
    }
}
