package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;

/**
 * Le constructeur de rapports (critère 11.3 du Devis, ADR-0098) : choisir une vue analytique, des colonnes, des
 * filtres, compter, voir le résultat et l'exporter en CSV.
 *
 * <p>La définition est vérifiée contre le catalogue — le dictionnaire de données des vues — avant toute lecture : la
 * liste blanche n'admet que ses vues et ses colonnes, et l'adaptateur ne reçoit que des valeurs à lier. Les vues
 * sont pseudonymisées et la base les filtre sur l'établissement de la session.
 */
public class ConstruireDesRapportsAnalytiques {

    /** Ce qu'un écran affiche d'un trait; au-delà, l'export. */
    public static final int APERCU = 500;
    static final String PERMISSION = "rapports.analytique.construire";

    private final LecteurAnalytique lecteur;
    private final ActivationsAnalytiques activations;

    public ConstruireDesRapportsAnalytiques(LecteurAnalytique lecteur, ActivationsAnalytiques activations) {
        this.lecteur = lecteur;
        this.activations = activations;
    }

    @Journalise(ActeJournalise.CONSULTER_LES_VUES_ANALYTIQUES)
    public CatalogueAnalytique catalogue(ContexteAutorisation contexte) {
        exigerLeConstructeur(contexte);
        return lecteur.catalogue();
    }

    @Journalise(ActeJournalise.CONSTRUIRE_UN_RAPPORT_ANALYTIQUE)
    public ResultatAnalytique apercu(ContexteAutorisation contexte, DefinitionDeRapport definition) {
        return lire(contexte, definition, APERCU);
    }

    /** Jusqu'à 50 000 lignes; le résultat dit s'il en reste. */
    @Journalise(ActeJournalise.EXPORTER_UN_RAPPORT_ANALYTIQUE)
    public ResultatAnalytique exporter(ContexteAutorisation contexte, DefinitionDeRapport definition) {
        return lire(contexte, definition, PageDeLecture.TAILLE_AU_PLUS);
    }

    private ResultatAnalytique lire(ContexteAutorisation contexte, DefinitionDeRapport definition, int lignes) {
        exigerLeConstructeur(contexte);
        return lecteur.lire(contexte.etablissement(), lecteur.catalogue().valider(definition),
                PageDeLecture.premieres(lignes));
    }

    void exigerLeConstructeur(ContexteAutorisation contexte) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);
        activations.de(contexte.etablissement()).exigerLeConstructeur();
    }
}
