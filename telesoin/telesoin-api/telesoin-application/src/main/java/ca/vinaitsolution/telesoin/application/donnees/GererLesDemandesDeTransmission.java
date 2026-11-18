package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.DemandeDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDemandesDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLaDemande;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;

/**
 * FONC-S04 (Contrat 10.23.03 d) vi)) — registre des demandes de transmission de l'organisme.
 *
 * <p>Qui saisit : l'administration de l'établissement, celle-là même qui exporte. La demande émane
 * de l'organisme, dont l'établissement est l'interlocuteur sur la plateforme; c'est donc lui qui
 * l'inscrit, avec le délai qu'il a fixé. La remise, elle, n'est jamais saisie : elle s'inscrit
 * d'elle-même quand un paquet est produit en réponse ({@link ExporterLesDonnees}). La même
 * permission couvre les deux gestes : qui peut emporter les données peut dire pour quelle demande.
 *
 * <p>Le délai de l'organisme se compte en jours civils de l'établissement (DYN-05).
 */
public class GererLesDemandesDeTransmission {

    private final DepotDemandesDeTransmission demandes;
    private final Horodatage horodatage;

    public GererLesDemandesDeTransmission(DepotDemandesDeTransmission demandes, Horodatage horodatage) {
        this.demandes = demandes;
        this.horodatage = horodatage;
    }

    @Journalise(ActeJournalise.CONSIGNER_UNE_DEMANDE_DE_TRANSMISSION)
    public VueDemande consigner(ContexteAutorisation contexte, TermesDeLaDemande termes) {
        contexte.exigerPermission("plateforme.donnees.exporter", Role.ROLE_TS_ADMINISTRATION);
        DemandeDeTransmission demande = DemandeDeTransmission.consigner(
                new Consignation(horodatage.nouvelIdentifiant(), contexte.etablissement(),
                        contexte.identifiantUtilisateur(), horodatage.maintenant()),
                termes, horodatage.horlogeDe(contexte.etablissement()));
        demandes.enregistrer(demande);
        return VueDemande.de(demande, horodatage.horlogeDe(contexte.etablissement()));
    }

    public List<VueDemande> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.donnees.exporter", Role.ROLE_TS_ADMINISTRATION);
        return demandes.lister(contexte.etablissement()).stream()
                .map(demande -> VueDemande.de(demande, horodatage.horlogeDe(contexte.etablissement())))
                .toList();
    }
}
