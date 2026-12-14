package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.AucuneInaptitudeEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.DepotInaptitudes;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.InaptitudeDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InaptitudeDejaConsignee;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Consigner l'inaptitude de l'usager à sa fiche, et la lever (US-646, ADR-0263). Consignée, elle ferme la première voie
 * de l'accès au dossier : l'usager n'est plus invité, et son compte, s'il en avait un, est suspendu pour ce motif — ses
 * invitations à lui révoquées, celles de ses proches gardées, puisque c'est par l'une d'elles que son représentant
 * reçoit son compte. Levée, elle lève cette suspension, et cette seule suspension.
 */
public class ConsignerLInaptitude {

    private final Sources sources;
    private final SuspendreLeCompteDeLUsager suspendre;
    private final SituationsDesUsagers situations;
    private final Supplier<UUID> identifiants;

    /** Ce que la consignation lit et écrit. */
    public record Sources(DepotUsagers usagers, DepotInaptitudes inaptitudes) {
    }

    /** Le jour du constat, au plus tard aujourd'hui, et sa précision : régime de protection, évaluation, jugement. */
    public record CommandeInaptitude(LocalDate constateeLe, String precision) {
    }

    public ConsignerLInaptitude(Sources sources, SuspendreLeCompteDeLUsager suspendre,
                                SituationsDesUsagers situations, Supplier<UUID> identifiants) {
        this.sources = sources;
        this.suspendre = suspendre;
        this.situations = situations;
        this.identifiants = identifiants;
    }

    @Journalise(ActeJournalise.CONSIGNER_L_INAPTITUDE)
    public UUID consigner(ContexteAutorisation contexte, IdentifiantUsager usager, CommandeInaptitude commande) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        if (sources.inaptitudes().enVigueur(contexte, usager).isPresent()) {
            throw new InaptitudeDejaConsignee();
        }
        InaptitudeDeLUsager inaptitude = InaptitudeDeLUsager.consigner(identifiants.get(),
                new InaptitudeDeLUsager.Constat(usager, contexte.etablissement(), commande.constateeLe(),
                        commande.precision()), situations.geste(contexte));
        sources.inaptitudes().enregistrer(inaptitude);
        suspendre.suspendre(contexte, usager, MotifDeSuspension.INAPTITUDE, inaptitude.identifiant());
        return inaptitude.identifiant();
    }

    @Journalise(ActeJournalise.LEVER_L_INAPTITUDE)
    public void lever(ContexteAutorisation contexte, IdentifiantUsager usager) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        InaptitudeDeLUsager inaptitude = sources.inaptitudes().enVigueur(contexte, usager)
                .orElseThrow(AucuneInaptitudeEnVigueur::new);
        GesteDuPersonnel geste = situations.geste(contexte);
        inaptitude.lever(geste);
        sources.inaptitudes().enregistrer(inaptitude);
        suspendre.lever(contexte, usager, MotifDeSuspension.INAPTITUDE, Optional.of(inaptitude.identifiant()));
    }
}
