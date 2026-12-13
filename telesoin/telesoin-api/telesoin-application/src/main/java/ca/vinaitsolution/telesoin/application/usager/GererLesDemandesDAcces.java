package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.DepotDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeRejet;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * La file des demandes d'accès au portail de l'établissement (US-650, ADR-0244) : la consulter, rapprocher une demande
 * d'une fiche et l'accepter, ou la rejeter avec un motif — sous la permission d'inviter au portail
 * ({@value AccesAuPortail#INVITER}). La concordance automatique et l'épuration passent ici aussi, sous le contexte du
 * système, pour que chaque acte ait sa ligne au journal.
 *
 * <p>La file ne montre que ce que l'usager a saisi; rien du dossier n'y paraît avant que l'intervenante choisisse la
 * fiche, qu'elle lit alors sous ses propres droits.
 */
public class GererLesDemandesDAcces {

    private final DepotDemandesDAcces demandes;
    private final DepotUsagers usagers;
    private final AccorderLAccesDeLaDemande accorder;
    private final Clock horloge;

    /** Une demande telle que l'intervenante la voit : la saisie de l'usager, sa réception et son échéance. */
    public record VueDemande(String identifiant, String prenom, String nom, LocalDate dateDeNaissance, String courriel,
                             Instant recueA, Instant echeance, String etat) {

        static VueDemande de(DemandeDAccesAuPortail demande) {
            DemandeDAccesAuPortail.Saisie saisie = demande.saisie();
            return new VueDemande(demande.identifiant().toString(), saisie.identite().prenom(), saisie.identite().nom(),
                    saisie.identite().dateDeNaissance(), saisie.courriel().valeur(), demande.reception().recueA(),
                    demande.reception().echeance(), demande.suivi().etat().name());
        }
    }

    public GererLesDemandesDAcces(DepotDemandesDAcces demandes, DepotUsagers usagers,
                                  AccorderLAccesDeLaDemande accorder, Clock horloge) {
        this.demandes = demandes;
        this.usagers = usagers;
        this.accorder = accorder;
        this.horloge = horloge;
    }

    /** Les demandes en attente, les plus anciennes d'abord. */
    @Journalise(ActeJournalise.CONSULTER_LES_DEMANDES_D_ACCES)
    public Page<VueDemande> consulter(ContexteAutorisation contexte, Pagination pagination) {
        AccesAuPortail.exigerLaPermission(contexte);
        Page<DemandeDAccesAuPortail> page = demandes.enAttente(contexte, horloge.instant(), pagination);
        return Page.de(page.elements().stream().map(VueDemande::de).toList(), pagination, page.total());
    }

    /** Rapproche la demande de cette fiche et l'accepte : accord consigné, lien envoyé au courriel de la fiche. */
    @Journalise(ActeJournalise.ACCEPTER_UNE_DEMANDE_D_ACCES)
    public VueInvitation accepter(ContexteAutorisation contexte, IdentifiantUsager usager, UUID demande) {
        AccesAuPortail.exigerLaPermission(contexte);
        DemandeDAccesAuPortail enAttente = exigerLaDemande(contexte, demande);
        return accorder.accorder(contexte, AccesAuPortail.exigerLaFiche(usagers, contexte, usager), enAttente);
    }

    /**
     * L'acceptation par la concordance automatique (US-650) : sans permission de personne, elle n'est admise que si la
     * fiche concorde — prénom, nom, date de naissance et courriel —, ce qui est l'unique raison de l'accepter seule.
     *
     * @throws DemandeDAccesIntrouvable si la fiche ne concorde pas
     */
    @Journalise(ActeJournalise.ACCEPTER_UNE_DEMANDE_D_ACCES)
    public VueInvitation accepterParConcordance(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                DemandeDAccesAuPortail demande) {
        Usager fiche = AccesAuPortail.exigerLaFiche(usagers, contexte, usager);
        if (!contexte.etablissement().equals(demande.etablissement())
                || demande.ficheConcordante(List.of(fiche)).isEmpty()) {
            throw new DemandeDAccesIntrouvable();
        }
        return accorder.accorderParConcordance(contexte, fiche, demande);
    }

    @Journalise(ActeJournalise.REJETER_UNE_DEMANDE_D_ACCES)
    public void rejeter(ContexteAutorisation contexte, UUID demande, String motif) {
        AccesAuPortail.exigerLaPermission(contexte);
        MotifDeRejet motifDeRejet = new MotifDeRejet(motif);
        DemandeDAccesAuPortail enAttente = exigerLaDemande(contexte, demande);
        enAttente.rejeter(motifDeRejet, contexte.identifiantUtilisateur(), horloge.instant());
        demandes.enregistrer(enAttente);
    }

    /** Efface les demandes échues de l'établissement du contexte; rend leur nombre. */
    @Journalise(ActeJournalise.EPURER_LES_DEMANDES_D_ACCES)
    public int epurer(ContexteAutorisation contexte) {
        return demandes.epurer(contexte.etablissement(), horloge.instant());
    }

    private DemandeDAccesAuPortail exigerLaDemande(ContexteAutorisation contexte, UUID demande) {
        return demandes.parIdentifiant(contexte, demande).orElseThrow(DemandeDAccesIntrouvable::new);
    }
}
