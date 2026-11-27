package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.DepotTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les tableaux de bord composés par l'établissement (critère 11.3 du Devis, ADR-0139).
 *
 * <p>Comme les rapports construits (ADR-0098) : chacun enregistre les siens; les partager à l'établissement est le
 * droit {@code rapports.vues.partager}; un tableau ne garde que ses définitions, qui se rafraîchissent sous les droits
 * de qui l'ouvre. Chaque tuile est vérifiée contre le dictionnaire à l'enregistrement — une tuile qui ne se lirait
 * pas ne s'enregistre pas. Un tableau que la personne ne voit pas est « introuvable », pour n'en confirmer
 * l'existence à personne.
 */
public class GererLesTableauxDeBord {

    private final DepotTableauxDeBord tableaux;
    private final LecteurAnalytique lecteur;
    private final ActivationsAnalytiques activations;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public GererLesTableauxDeBord(DepotTableauxDeBord tableaux, LecteurAnalytique lecteur,
                                  ActivationsAnalytiques activations, Clock horloge, Supplier<UUID> identifiants) {
        this.tableaux = tableaux;
        this.lecteur = lecteur;
        this.activations = activations;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    @Journalise(ActeJournalise.CONSULTER_LES_TABLEAUX_DE_BORD)
    public List<TableauDeBord> lister(ContexteAutorisation contexte) {
        DroitsDuConstructeur.exiger(contexte, activations);
        return tableaux.visibles(contexte.etablissement(), contexte.identifiantUtilisateur()).stream()
                .filter(tableau -> tableau.estVisiblePar(contexte.identifiantUtilisateur())).toList();
    }

    @Journalise(ActeJournalise.ENREGISTRER_UN_TABLEAU_DE_BORD)
    public TableauDeBord enregistrer(ContexteAutorisation contexte, TableauDeBord.Contenu contenu) {
        exigerLeDroitDEnregistrer(contexte, contenu);
        TableauDeBord tableau = TableauDeBord.nouveau(identifiants.get(), contexte.etablissement(),
                contexte.identifiantUtilisateur(), contenu, horloge.instant());
        exigerDesTuilesLisibles(tableau);
        exigerUnNomLibre(contexte, tableau.nom(), null);
        tableaux.enregistrer(tableau);
        return tableau;
    }

    @Journalise(ActeJournalise.ENREGISTRER_UN_TABLEAU_DE_BORD)
    public TableauDeBord modifier(ContexteAutorisation contexte, String identifiant, TableauDeBord.Contenu contenu) {
        exigerLeDroitDEnregistrer(contexte, contenu);
        TableauDeBord courant = sien(contexte, identifiant);
        TableauDeBord modifie = courant.modifier(contexte.identifiantUtilisateur(), contenu, horloge.instant());
        exigerDesTuilesLisibles(modifie);
        exigerUnNomLibre(contexte, modifie.nom(), courant.identifiant());
        tableaux.enregistrer(modifie);
        return modifie;
    }

    @Journalise(ActeJournalise.ENREGISTRER_UN_TABLEAU_DE_BORD)
    public void supprimer(ContexteAutorisation contexte, String identifiant) {
        DroitsDuConstructeur.exiger(contexte, activations);
        tableaux.supprimer(contexte.etablissement(), sien(contexte, identifiant).identifiant());
    }

    private void exigerLeDroitDEnregistrer(ContexteAutorisation contexte, TableauDeBord.Contenu contenu) {
        DroitsDuConstructeur.exiger(contexte, activations);
        if (contenu.partage() == PorteeDuPartage.ETABLISSEMENT) {
            DroitsDuConstructeur.exigerLePartage(contexte);
        }
    }

    private void exigerDesTuilesLisibles(TableauDeBord tableau) {
        CatalogueAnalytique catalogue = lecteur.catalogue();
        tableau.tuiles().forEach(tuile -> catalogue.validerGraphique(tuile.graphique()));
    }

    private TableauDeBord sien(ContexteAutorisation contexte, String identifiant) {
        TableauDeBord tableau = tableaux.tableau(contexte.etablissement(), cle(identifiant))
                .filter(trouve -> trouve.estVisiblePar(contexte.identifiantUtilisateur()))
                .orElseThrow(() -> introuvable(identifiant));
        if (!tableau.appartientA(contexte.identifiantUtilisateur())) {
            throw new AccesRefuse("refus.application.analytique.tableau-d-un-autre",
                    "Seule la personne qui a enregistré ce tableau de bord le modifie ou le supprime.");
        }
        return tableau;
    }

    private void exigerUnNomLibre(ContexteAutorisation contexte, String nom, UUID sauf) {
        if (tableaux.nomPris(contexte.etablissement(), contexte.identifiantUtilisateur(), nom, sauf)) {
            throw new RegleMetierViolee("refus.application.analytique.nom-de-tableau-pris",
                    "Vous avez déjà un tableau de bord nommé « {{nom}} ».", ParametreDeRefus.texte("nom", nom));
        }
    }

    private static UUID cle(String identifiant) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw introuvable(identifiant);
        }
    }

    private static RessourceIntrouvable introuvable(String identifiant) {
        return new RessourceIntrouvable("refus.application.analytique.tableau-introuvable",
                "Tableau de bord introuvable : {{identifiant}}", ParametreDeRefus.texte("identifiant", identifiant));
    }
}
