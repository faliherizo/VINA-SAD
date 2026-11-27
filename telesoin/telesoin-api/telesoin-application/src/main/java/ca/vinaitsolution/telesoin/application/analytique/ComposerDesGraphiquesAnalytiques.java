package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.AgregateurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DonneesDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteDeGraphique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Composer ou rafraîchir le graphique d'une tuile de tableau de bord (critère 11.3 du Devis, ADR-0139).
 *
 * <p>Mêmes droits, même cloisonnement et même journalisation que le constructeur de rapports (ADR-0098) : la
 * permission {@code rapports.analytique.construire}, le paramètre {@code constructeurDeRapports} de l'établissement,
 * la liste blanche du dictionnaire des vues analytiques, et une lecture que la base filtre sur l'établissement de la
 * session. Rafraîchir un tableau, c'est rejouer ainsi chacune de ses tuiles, sous les droits de qui l'ouvre.
 */
public class ComposerDesGraphiquesAnalytiques {

    private final LecteurAnalytique lecteur;
    private final AgregateurAnalytique agregateur;
    private final ActivationsAnalytiques activations;

    public ComposerDesGraphiquesAnalytiques(LecteurAnalytique lecteur, AgregateurAnalytique agregateur,
                                            ActivationsAnalytiques activations) {
        this.lecteur = lecteur;
        this.agregateur = agregateur;
        this.activations = activations;
    }

    @Journalise(ActeJournalise.COMPOSER_UN_GRAPHIQUE_ANALYTIQUE)
    public DonneesDeGraphique composer(ContexteAutorisation contexte, DefinitionDeGraphique definition) {
        DroitsDuConstructeur.exiger(contexte, activations);
        RequeteDeGraphique requete = lecteur.catalogue().validerGraphique(definition);
        return DonneesDeGraphique.composer(requete, agregateur.agreger(contexte.etablissement(), requete));
    }
}
