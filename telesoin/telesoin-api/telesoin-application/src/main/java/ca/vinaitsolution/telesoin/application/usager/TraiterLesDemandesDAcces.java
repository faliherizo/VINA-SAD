package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.DepotDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.usager.FichesParNaissance;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.util.Optional;

/**
 * Le traitement de la file des demandes d'accès d'un établissement, hors de toute requête (US-650, ADR-0244) : épurer
 * les échues, puis examiner une fois chaque nouvelle demande. Une concordance unique — prénom, nom et date de naissance
 * normalisés, <strong>et</strong> courriel égal à celui de la fiche — l'accepte; sinon, ou si l'invitation ne peut
 * pas partir (compte déjà ouvert, aucun courriel à la fiche…), elle attend une intervenante.
 *
 * <p>Hors de la requête, le temps de cet examen ne se lit pas dans la réponse du formulaire public.
 */
public class TraiterLesDemandesDAcces {

    private final DepotDemandesDAcces demandes;
    private final FichesParNaissance fiches;
    private final GererLesDemandesDAcces gerer;
    private final Clock horloge;

    /** Ce qu'un passage a fait : les demandes épurées, examinées et acceptées. */
    public record Bilan(int epurees, int examinees, int acceptees) {
    }

    public TraiterLesDemandesDAcces(DepotDemandesDAcces demandes, FichesParNaissance fiches,
                                    GererLesDemandesDAcces gerer, Clock horloge) {
        this.demandes = demandes;
        this.fiches = fiches;
        this.gerer = gerer;
        this.horloge = horloge;
    }

    public Bilan traiter(IdentifiantEtablissement etablissement) {
        ContexteAutorisation systeme = ContexteAutorisation.systeme(etablissement);
        int epurees = gerer.epurer(systeme);
        int examinees = 0;
        int acceptees = 0;
        for (DemandeDAccesAuPortail demande : demandes.aExaminer(etablissement)) {
            examinees++;
            acceptees += examiner(systeme, demande) ? 1 : 0;
        }
        return new Bilan(epurees, examinees, acceptees);
    }

    private boolean examiner(ContexteAutorisation systeme, DemandeDAccesAuPortail demande) {
        Optional<Usager> fiche = demande.ficheConcordante(fiches.neesLe(systeme.etablissement(),
                demande.saisie().identite().dateDeNaissance()));
        boolean acceptee = fiche.isPresent() && accepter(systeme, fiche.get(), demande);
        demande.marquerExaminee(horloge.instant());
        demandes.enregistrer(demande);
        return acceptee;
    }

    /** Un refus de règle laisse la demande en attente d'une intervenante, qui en verra la raison en l'acceptant. */
    private boolean accepter(ContexteAutorisation systeme, Usager fiche, DemandeDAccesAuPortail demande) {
        try {
            gerer.accepterParConcordance(systeme, fiche.identifiant(), demande);
            return true;
        } catch (RegleMetierViolee refus) {
            return false;
        }
    }
}
