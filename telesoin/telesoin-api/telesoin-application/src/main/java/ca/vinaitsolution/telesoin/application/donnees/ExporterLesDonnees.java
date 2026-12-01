package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.donnees.DemandeDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDemandesDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FormeDeLArchive;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.io.OutputStream;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * FONC-S03 (Contrat 10.09) — l'organisme accède librement à ses données : l'établissement emporte,
 * seul et sans contrepartie, la totalité de ce que la plateforme détient pour lui, dans un format
 * ouvert, avec le dictionnaire qui le rend lisible et le manifeste qui le rend vérifiable (FONC-T07).
 *
 * <p>Le paquet est écrit en flux vers le demandeur et n'est jamais conservé : une copie complète
 * des renseignements de santé laissée sur le serveur serait une exposition de plus, sans usage. La
 * plateforme garde la preuve — empreintes, volumes, auteur, date — et, s'il répond à une demande
 * de l'organisme (FONC-S04), la remise de cette demande.
 *
 * <p>La décision d'accès est prise deux fois : par {@link #verifier}, avant que la réponse ne
 * commence (un refus doit pouvoir être un refus, non une archive tronquée), puis par
 * {@link #executer}, qui ne fait confiance à aucun appel antérieur.
 *
 * <p>L'archive est chiffrée pour la clé publique du destinataire que l'établissement a enregistrée, en clair s'il
 * n'en a pas (Devis 20.2; ADR-0083). {@link #verifier} en annonce la forme, que le nom du fichier reprend.
 */
public class ExporterLesDonnees {

    private final ProductionPourLeDestinataire production;
    private final DepotPaquetsDeDonnees paquets;
    private final DepotDemandesDeTransmission demandes;
    private final Horodatage horodatage;

    public ExporterLesDonnees(ProductionPourLeDestinataire production, DepotPaquetsDeDonnees paquets,
                              DepotDemandesDeTransmission demandes, Horodatage horodatage) {
        this.production = production;
        this.paquets = paquets;
        this.demandes = demandes;
        this.horodatage = horodatage;
    }

    /** Refuse, avant toute écriture, un export que {@link #executer} refuserait, et en annonce la forme. */
    public FormeDeLArchive verifier(ContexteAutorisation contexte, Optional<UUID> demande) {
        contexte.exigerPermission("plateforme.donnees.exporter", Role.ROLE_TS_ADMINISTRATION);
        demande.ifPresent(identifiant -> demandeEnAttente(contexte, identifiant));
        return production.forme(contexte.etablissement());
    }

    @Journalise(ActeJournalise.EXPORTER_LES_DONNEES)
    public VuePaquet executer(ContexteAutorisation contexte, Optional<UUID> demande, FormeDeLArchive annoncee,
                              OutputStream destination) {
        contexte.exigerPermission("plateforme.donnees.exporter", Role.ROLE_TS_ADMINISTRATION);
        Optional<DemandeDeTransmission> servie = demande.map(identifiant -> demandeEnAttente(contexte, identifiant));

        EnTeteDuPaquet entete = new EnTeteDuPaquet(horodatage.nouvelIdentifiant(), contexte.etablissement(),
                horodatage.maintenant(), contexte.identifiantUtilisateur());
        PaquetDeDonnees paquet = production.produire(entete, annoncee, demande, destination);

        paquets.enregistrer(paquet);
        servie.ifPresent(attente -> demandes.enregistrer(attente.remettre(paquet.remise())));
        return VuePaquet.de(paquet);
    }

    /** Les paquets déjà produits, leur manifeste compris. */
    public List<VuePaquet> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.donnees.exporter", Role.ROLE_TS_ADMINISTRATION);
        return paquets.lister(contexte.etablissement()).stream().map(VuePaquet::de).toList();
    }

    private DemandeDeTransmission demandeEnAttente(ContexteAutorisation contexte, UUID identifiant) {
        DemandeDeTransmission demande = demandes.trouver(contexte.etablissement(), identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.donnees.demande-transmission-introuvable",
                        "Demande de transmission introuvable."));
        if (demande.estRemise()) {
            throw new RegleMetierViolee("refus.application.donnees.demande-deja-recu-remise-nouvelle-demande-organisme",
                    "Cette demande a déjà reçu sa remise; une nouvelle demande de "
                    + "l'organisme se consigne à part.");
        }
        return demande;
    }
}
