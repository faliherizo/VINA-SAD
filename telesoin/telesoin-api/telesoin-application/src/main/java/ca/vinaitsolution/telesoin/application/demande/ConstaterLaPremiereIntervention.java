package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Instant;
import java.util.UUID;

/**
 * La première intervention d'une demande, constatée d'après le premier service rendu qui s'y rattache
 * (critère 2.3, ADR-0029, ADR-0043) : plus de déclaration à la main obligatoire.
 *
 * <p>C'est la conséquence d'un geste fait ailleurs — la confirmation d'un service, que son auteur a le droit
 * de faire —, non un traitement de la demande : aucune permission des demandes n'est exigée de lui. La
 * demande doit exister dans l'établissement; le jalon déjà posé reste.
 */
public class ConstaterLaPremiereIntervention {

    private final AccesAuxDemandes acces;

    public ConstaterLaPremiereIntervention(SourcesDesDemandes sources) {
        this.acces = new AccesAuxDemandes(sources);
    }

    @Journalise(ActeJournalise.CONSTATER_LA_PREMIERE_INTERVENTION)
    public void constater(ContexteAutorisation contexte, UUID demande, Instant debut) {
        acces.sources().demandes().demande(contexte, demande)
                .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()))
                .filter(trouvee -> trouvee.constaterPremiereIntervention(debut, acces.acte(contexte)))
                .ifPresent(this::enregistrer);
    }

    private void enregistrer(DemandeDeService demande) {
        acces.sources().demandes().enregistrer(demande);
    }
}
