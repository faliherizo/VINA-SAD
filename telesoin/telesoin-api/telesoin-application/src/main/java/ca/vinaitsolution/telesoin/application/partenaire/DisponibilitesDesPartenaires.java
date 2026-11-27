package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import java.time.LocalDate;
import java.util.List;

/**
 * Les disponibilités des partenaires (critère 8.4, ADR-0077) : le partenaire déclare, depuis son portail, combien de
 * nouvelles prises en charge il peut accepter sur une période; l'établissement les lit au répertoire avant d'orienter
 * une demande. En ajout seul; la plus récente qui couvre un jour fait foi.
 */
public class DisponibilitesDesPartenaires {

    private final AccesAuxPartenaires acces;
    private final DepotDisponibilitesDesPartenaires disponibilites;

    public DisponibilitesDesPartenaires(SourcesDesPartenaires sources,
                                        DepotDisponibilitesDesPartenaires disponibilites) {
        this.acces = new AccesAuxPartenaires(sources);
        this.disponibilites = disponibilites;
    }

    /** Une période déclarée, et ses places. */
    public record CommandeDisponibilite(LocalDate du, LocalDate au, Integer places, String precision) {
    }

    public record VueDisponibilite(String du, String au, int places, String precision, String par, String le) {
    }

    /** Celle qui fait foi aujourd'hui, s'il en est une, et toutes celles qui ne sont pas échues. */
    public record VueDisponibilites(String partenaire, VueDisponibilite aujourdhui, List<VueDisponibilite> declarees) {
    }

    @Journalise(ActeJournalise.DECLARER_UNE_DISPONIBILITE)
    public VueDisponibilites declarer(ContexteAutorisation contexte, CommandeDisponibilite commande) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        Partenaire partenaire = acces.exigerLaFonction(contexte, FonctionDuPortail.DISPONIBILITES).partenaire();
        if (commande == null || commande.du() == null || commande.au() == null || commande.places() == null) {
            throw new RegleMetierViolee("refus.application.partenaire.indiquez-periode-nombre-places",
                    "Indiquez la période et le nombre de places.");
        }
        if (commande.au().isBefore(acces.aujourdhui(contexte))) {
            throw new RegleMetierViolee("refus.application.partenaire.disponibilite-declare-aujourd-hui-plus-tard",
                    "Une disponibilité se déclare pour aujourd'hui ou plus tard.");
        }
        disponibilites.ajouter(new DisponibiliteDuPartenaire(acces.nouvelIdentifiant(), contexte.etablissement(),
                partenaire.identifiant(), commande.du(), commande.au(), commande.places(), commande.precision(),
                contexte.identifiantUtilisateur(), acces.maintenant(contexte)));
        return vue(contexte, partenaire);
    }

    @Journalise(ActeJournalise.CONSULTER_LE_PORTAIL_PARTENAIRE)
    public VueDisponibilites mesDisponibilites(ContexteAutorisation contexte) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        return vue(contexte, acces.exigerLaFonction(contexte, FonctionDuPortail.DISPONIBILITES).partenaire());
    }

    @Journalise(ActeJournalise.CONSULTER_LE_REPERTOIRE_DES_PARTENAIRES)
    public VueDisponibilites duPartenaire(ContexteAutorisation contexte, String partenaire) {
        AccesAuxPartenaires.exigerLaConsultationDuRepertoire(contexte);
        return vue(contexte, acces.partenaire(contexte, partenaire));
    }

    private VueDisponibilites vue(ContexteAutorisation contexte, Partenaire partenaire) {
        LocalDate aujourdhui = acces.aujourdhui(contexte);
        List<DisponibiliteDuPartenaire> declarees = disponibilites.depuis(contexte, partenaire.identifiant(),
                aujourdhui);
        return new VueDisponibilites(partenaire.identifiant().toString(),
                DisponibiliteDuPartenaire.enVigueurLe(declarees, aujourdhui).map(une -> vue(contexte, une))
                        .orElse(null),
                declarees.stream().map(une -> vue(contexte, une)).toList());
    }

    private VueDisponibilite vue(ContexteAutorisation contexte, DisponibiliteDuPartenaire une) {
        return new VueDisponibilite(une.du().toString(), une.au().toString(), une.places(), une.precision(), une.par(),
                une.le().atZone(acces.horloge(contexte).getZone()).toLocalDateTime().toString());
    }
}
