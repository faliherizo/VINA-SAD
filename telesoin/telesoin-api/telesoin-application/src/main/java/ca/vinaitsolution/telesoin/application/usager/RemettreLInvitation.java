package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.CoordonneesDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.InvitationEmise;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * La remise d'une invitation au portail par les canaux choisis (US-644, ADR-0244). Ce qui part à distance part ici,
 * une part par message, à la coordonnée de la fiche; ce qui reste est rendu au personnel, une seule fois.
 *
 * <p>Tout se vérifie <strong>avant</strong> l'émission — coordonnée à la fiche, fournisseur configuré, origine publique
 * du lien —, pour qu'aucune invitation ne naisse sans pouvoir être remise. Le code part avant le lien : si le second
 * envoi échoue, ce qui a pu partir seul ne permet rien.
 */
public final class RemettreLInvitation {

    private final Map<CanalDeRemise, MessagerieDesInvitations> messageries = new EnumMap<>(CanalDeRemise.class);
    private final AdresseDActivation adresse;
    private final ExpediteurDesInvitations expediteur;

    /** Ce que le personnel voit au retour : la part qui n'est pas partie à distance, sinon rien. */
    public record PartsAMontrer(Optional<String> code, Optional<String> lien) {
    }

    public RemettreLInvitation(List<MessagerieDesInvitations> messageries, AdresseDActivation adresse,
                               ExpediteurDesInvitations expediteur) {
        messageries.forEach(messagerie -> this.messageries.put(messagerie.canal(), messagerie));
        this.adresse = adresse;
        this.expediteur = expediteur;
    }

    /** Refuse, avant toute émission, la remise qui ne pourrait pas aboutir. */
    public void exigerPossible(RemiseDeLInvitation remise, CoordonneesDeRemise coordonnees) {
        coordonnees.exigerPour(remise);
        if (remise.codeEnvoye()) {
            disponible(remise.code());
        }
        if (remise.lienEnvoye()) {
            disponible(remise.lien());
            if (!adresse.estConfiguree()) {
                throw CanalDeRemiseIndisponible.pour(remise.lien());
            }
        }
    }

    /** Envoie les parts à distance, et rend celles que le personnel remettra lui-même. */
    public PartsAMontrer remettre(IdentifiantEtablissement etablissement, CommandeDeRemise commande,
                                  CoordonneesDeRemise coordonnees, InvitationEmise emise) {
        RemiseDeLInvitation remise = commande.remise();
        Envoi envoi = new Envoi(commande, coordonnees, expediteur.de(etablissement));
        String code = emise.code().valeur();
        String jeton = emise.jeton().valeur();
        if (remise.codeEnvoye()) {
            envoi.partir(remise.code(), PartDeLInvitation.CODE, code);
        }
        if (remise.lienEnvoye()) {
            envoi.partir(remise.lien(), PartDeLInvitation.LIEN, adresse.complete(jeton));
        }
        return new PartsAMontrer(remise.codeEnvoye() ? Optional.empty() : Optional.of(code),
                remise.lienEnvoye() ? Optional.empty() : Optional.of(AdresseDActivation.relative(jeton)));
    }

    /**
     * Refuse, avant toute émission, le lien d'une demande d'accès (US-650) qui ne pourrait pas partir : courriel à la
     * fiche, messagerie de courriel et origine publique exigés. Aucun code ne part : il n'y en a aucun à remettre.
     */
    public void exigerLeLienDeLaDemandePossible(CoordonneesDeRemise coordonnees) {
        coordonnees.destinataire(CanalDeRemise.COURRIEL);
        disponible(CanalDeRemise.COURRIEL);
        if (!adresse.estConfiguree()) {
            throw CanalDeRemiseIndisponible.pour(CanalDeRemise.COURRIEL);
        }
    }

    /** Envoie le lien d'une demande d'accès, seul, au courriel de la fiche, dans la langue de la demande. */
    public void remettreLeLienDeLaDemande(IdentifiantEtablissement etablissement, LangueDeLInvitation langue,
                                          CoordonneesDeRemise coordonnees, InvitationEmise emise) {
        disponible(CanalDeRemise.COURRIEL).remettre(new MessageDInvitation(
                coordonnees.destinataire(CanalDeRemise.COURRIEL), langue, PartDeLInvitation.LIEN_SANS_CODE,
                adresse.completeDeLaDemande(emise.jeton().valeur()), expediteur.de(etablissement)));
    }

    private MessagerieDesInvitations disponible(CanalDeRemise canal) {
        MessagerieDesInvitations messagerie = messageries.get(canal);
        if (messagerie == null || !messagerie.estDisponible()) {
            throw CanalDeRemiseIndisponible.pour(canal);
        }
        return messagerie;
    }

    /** Un message par part, chacun à la coordonnée que la fiche porte pour son canal. */
    private final class Envoi {

        private final CommandeDeRemise commande;
        private final CoordonneesDeRemise coordonnees;
        private final Optional<String> expediteurDeLEtablissement;

        Envoi(CommandeDeRemise commande, CoordonneesDeRemise coordonnees, Optional<String> expediteur) {
            this.commande = commande;
            this.coordonnees = coordonnees;
            this.expediteurDeLEtablissement = expediteur;
        }

        void partir(CanalDeRemise canal, PartDeLInvitation part, String valeur) {
            disponible(canal).remettre(new MessageDInvitation(coordonnees.destinataire(canal), commande.langue(), part,
                    valeur, expediteurDeLEtablissement));
        }
    }
}
