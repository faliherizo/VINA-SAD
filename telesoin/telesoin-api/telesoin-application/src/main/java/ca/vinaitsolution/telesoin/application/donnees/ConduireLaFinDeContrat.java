package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FormeDeLArchive;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.io.OutputStream;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * FONC-S05 (Contrat 10.05, 10.06) — l'exploitation conduit l'extraction de fin de contrat d'un
 * établissement en clôture : elle suit l'échéance, produit le paquet de réversibilité, en consigne la
 * remise à l'organisme.
 *
 * <p>C'est l'exploitation, et non l'administration de l'établissement, qui produit : l'obligation
 * est celle du fournisseur (« le FOURNISSEUR doit procéder à l'extraction »), et les sessions de
 * l'établissement cessent à l'engagement de la clôture — personne de son côté ne pourrait plus le
 * faire. Le paquet est le même que celui de l'export complet (ADR-0014) : mêmes fichiers, même
 * dictionnaire, même manifeste et mêmes empreintes, produits par la même {@link ProductionPourLeDestinataire},
 * et chiffrés de la même façon pour la clé du destinataire de l'établissement (ADR-0083).
 *
 * <p>Seul cas d'utilisation de ce contexte qui franchit la cloison des établissements, et il le fait
 * au même titre que le registre des établissements : sur le rôle d'exploitation, réexigé à chaque
 * méthode, et pour un établissement dont la clôture est engagée.
 */
public class ConduireLaFinDeContrat {

    private final ProductionPourLeDestinataire production;
    private final DepotPaquetsDeDonnees paquets;
    private final DepotFinsDeContrat finsDeContrat;
    private final Horodatage horodatage;

    public ConduireLaFinDeContrat(ProductionPourLeDestinataire production, DepotPaquetsDeDonnees paquets,
                                  DepotFinsDeContrat finsDeContrat, Horodatage horodatage) {
        this.production = production;
        this.paquets = paquets;
        this.finsDeContrat = finsDeContrat;
        this.horodatage = horodatage;
    }

    /** Le paquet remis, et le moyen, déclaré, par lequel il l'a été. */
    public record RemiseDemandee(UUID paquet, String moyen) {
    }

    public VueFinDeContrat consulter(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return vue(engagee(code));
    }

    /**
     * Refuse, avant toute écriture, une production que {@link #produire} refuserait, et en annonce la forme :
     * chiffrée pour la clé du destinataire que l'établissement a enregistrée, ou en clair (ADR-0083).
     */
    public FormeDeLArchive verifierLaProduction(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        FinDeContrat fin = engagee(code);
        fin.exigerQueLaRemiseResteAFaire();
        return production.forme(fin.etablissement());
    }

    /** Écrit le paquet de l'établissement en clôture vers la destination et en garde la preuve. */
    @Journalise(ActeJournalise.EXPORTER_LES_DONNEES)
    public VuePaquet produire(ContexteAutorisation contexte, @EtablissementVise String code, FormeDeLArchive annoncee,
                              OutputStream destination) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        FinDeContrat fin = engagee(code);
        fin.exigerQueLaRemiseResteAFaire();

        EnTeteDuPaquet entete = new EnTeteDuPaquet(horodatage.nouvelIdentifiant(), fin.etablissement(),
                horodatage.maintenant(), contexte.identifiantUtilisateur());
        PaquetDeDonnees paquet = production.produire(entete, annoncee, Optional.empty(), destination);
        paquets.enregistrer(paquet);
        return VuePaquet.de(paquet);
    }

    @Journalise(ActeJournalise.TRANSMETTRE_LES_DONNEES)
    public VueFinDeContrat remettre(ContexteAutorisation contexte, @EtablissementVise String code, RemiseDemandee demande) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        FinDeContrat fin = engagee(code);
        PaquetDeDonnees paquet = paquets.lister(fin.etablissement()).stream()
                .filter(candidat -> candidat.entete().identifiant().equals(demande.paquet()))
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.donnees.paquet-introuvable-etablissement",
                        "Paquet introuvable pour cet établissement."));
        FinDeContrat remise = fin.remettre(paquet, demande.moyen(), contexte.identifiantUtilisateur(),
                horodatage.maintenant());
        finsDeContrat.enregistrer(remise);
        return vue(remise);
    }

    private FinDeContrat engagee(String code) {
        return finsDeContrat.de(new IdentifiantEtablissement(code))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.donnees.aucune-fin-contrat-engagee-etablissement",
                        "Aucune fin de contrat engagée pour l'établissement « {{code}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
    }

    private VueFinDeContrat vue(FinDeContrat fin) {
        List<VuePaquet> depuisLEngagement = paquets.lister(fin.etablissement()).stream()
                .filter(paquet -> !paquet.entete().produitA().isBefore(fin.engagement().engageeA()))
                .map(VuePaquet::de)
                .toList();
        return VueFinDeContrat.de(fin, depuisLEngagement, horodatage.horlogeDe(fin.etablissement()));
    }
}
