package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PointAForer;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Le détail d'un point d'une tuile de tableau de bord (critère 11.2 du Devis, US-618, ADR-0220) : les lignes de la vue
 * analytique qui composent le point.
 *
 * <p>Mêmes droits, même cloisonnement que la tuile elle-même (ADR-0139) : la permission de construire, l'activation du
 * constructeur par l'établissement, la liste blanche du dictionnaire, et une lecture que la base filtre sur
 * l'établissement de la session. Les vues étant pseudonymisées, le détail l'est : il ne nomme jamais un usager, et
 * n'ouvre à personne une donnée que le constructeur de rapports lui aurait refusée.
 */
public class ForerUneTuile {

    private final LecteurAnalytique lecteur;
    private final ActivationsAnalytiques activations;

    public ForerUneTuile(LecteurAnalytique lecteur, ActivationsAnalytiques activations) {
        this.lecteur = lecteur;
        this.activations = activations;
    }

    /** Au plus {@link ConstruireDesRapportsAnalytiques#APERCU} lignes; le résultat dit s'il en reste. */
    @Journalise(ActeJournalise.CONSULTER_LE_DETAIL_D_UN_INDICATEUR)
    public ResultatAnalytique detail(ContexteAutorisation contexte, DefinitionDeGraphique definition,
                                     PointAForer point) {
        DroitsDuConstructeur.exiger(contexte, activations);
        RequeteDeGraphique graphique = lecteur.catalogue().validerGraphique(definition);
        return lecteur.lire(contexte.etablissement(), point.detailDans(graphique),
                PageDeLecture.premieres(ConstruireDesRapportsAnalytiques.APERCU));
    }
}
