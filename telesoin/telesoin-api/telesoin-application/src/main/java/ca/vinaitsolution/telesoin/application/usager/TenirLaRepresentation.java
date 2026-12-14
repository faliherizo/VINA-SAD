package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeFinDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import ca.vinaitsolution.telesoin.domain.usager.RepresentationIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.UUID;

/**
 * Tenir la représentation de l'usager (US-646, ADR-0263) : la réviser — qualité confirmée, pièce revue, nouvelle
 * échéance —, ou y mettre fin, ce qui révoque son consentement avec effet immédiat et l'invitation qui attendait encore.
 * Une représentation d'une autre fiche est introuvable d'ici, comme si elle n'existait pas.
 */
public class TenirLaRepresentation {

    private final Sources sources;
    private final SituationsDesUsagers situations;

    /** Ce que la tenue lit et écrit. */
    public record Sources(DepotUsagers usagers, DepotRepresentations representations,
                          DepotConsentements consentements, DepotInvitationsAuPortailDeLUsager invitations,
                          ConsulterLesReferentiels referentiels) {
    }

    public TenirLaRepresentation(Sources sources, SituationsDesUsagers situations) {
        this.sources = sources;
        this.situations = situations;
    }

    @Journalise(ActeJournalise.REVISER_LA_REPRESENTATION)
    public void reviser(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant,
                        DesignerUnRepresentant.CommandeTitre commande) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        Usager fiche = AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        Representation representation = deLaFiche(contexte, usager, identifiant);
        GesteDuPersonnel geste = situations.geste(contexte);
        representation.reviser(new TitresDeRepresentation(sources.referentiels(), situations)
                .titre(contexte, fiche, commande.saisie(), geste), geste);
        sources.representations().enregistrer(representation);
    }

    @Journalise(ActeJournalise.METTRE_FIN_A_LA_REPRESENTATION)
    public void mettreFin(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        Representation representation = deLaFiche(contexte, usager, identifiant);
        new FinDesRepresentations(sources.representations(), sources.consentements(), sources.invitations())
                .terminer(contexte, representation, MotifDeFinDeRepresentation.RETRAIT_PAR_L_EQUIPE,
                        situations.geste(contexte));
    }

    private Representation deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        return sources.representations().deLaFiche(contexte, usager).stream()
                .filter(representation -> representation.identifiant().equals(identifiant))
                .findFirst().orElseThrow(RepresentationIntrouvable::new);
    }
}
