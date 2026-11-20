package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Chronologie du dossier : une seule liste datée de tout ce qui est arrivé.
 *
 * <p><strong>Vue dérivée, jamais un magasin tenu en parallèle</strong> (règle H1, même principe
 * qu'AD-26 pour les rapports) : une chronologie qui contredirait les volets ferait douter des deux.
 * Sur une cohorte de quatre cents personnes, la recalculer à chaque affichage est instantané, et
 * cela dispense d'une mécanique d'invalidation dont chaque défaut produirait une histoire fausse.
 *
 * <p>L'ordre est celui de la <strong>survenue clinique</strong>, non de la saisie. La saisie
 * différée existe — une visite d'hier soir consignée ce matin — et ordonner sur la saisie
 * raconterait une histoire que personne n'a vécue. Les deux dates sont conservées : c'est ce qui
 * distingue « l'événement a eu lieu le 3 » de « on l'a su le 9 ».
 *
 * <p><strong>Portée</strong> (FONC-T01). Ses sept sources se lisent sous le même titre : à portée
 * d'équipe, la chronologie d'un usager qu'aucune équipe active de la personne ne suit est refusée
 * entière, plutôt que de montrer ce qu'un volet aurait caché.
 *
 * <p><strong>Porte du soin</strong> (DYN-09). Elle exige la consultation du dossier en plus du titre
 * d'accès : ce titre admet l'usager lui-même et le proche consenti, à qui ne sont destinées ni les
 * alertes ni les lectures non relues qu'elle rassemble. La porte du transport les tenait à l'écart;
 * la permission le fait ici, ce qui ouvre l'adresse à un rôle personnalisé qui la porte.
 */
public class ConsulterLaChronologie {

    private static final int MESURES_MAXIMUM = 60;
    private static final int ALERTES_MAXIMUM = 30;
    private static final int CONSULTATIONS_MAXIMUM = 30;
    private static final int SYNTHESES_MAXIMUM = 10;

    private final Depots depots;
    private final PorteeDuDossier portee;
    private final ConsulterLesReferentiels referentiels;

    public ConsulterLaChronologie(Depots depots, PorteeDuDossier portee, ConsulterLesReferentiels referentiels) {
        this.referentiels = referentiels;
        this.depots = depots;
        this.portee = portee;
    }

    /** Les sept sources de la chronologie, regroupées : sept paramètres se permuteraient. */
    public record Depots(DepotProblemes problemes, DepotAllergies allergies,
                         DepotMedication medication, DepotConsultations consultations,
                         DepotMesures mesures, DepotAlertes alertes, DepotSyntheses syntheses) {
    }

    /** Nature d'une entrée — sert aux filtres de l'écran, et à rien d'autre. */
    public enum Nature {
        PROBLEME("Problème de santé"),
        ALLERGIE("Allergie"),
        MEDICATION("Médication"),
        CONSULTATION("Consultation"),
        MESURE("Mesure"),
        ALERTE("Alerte"),
        INTERPRETATION("Aide à l'interprétation");

        private final String libelle;

        Nature(String libelle) {
            this.libelle = libelle;
        }

        public String libelle() {
            return libelle;
        }
    }

    /**
     * Une entrée de la chronologie.
     *
     * <p>{@code survenueA} est la date clinique, {@code saisieA} celle de la consignation. Elles
     * coïncident souvent ; quand elles diffèrent, l'écran l'affiche, parce que l'écart est parfois
     * l'explication de ce qui a suivi.
     */
    public record Entree(String identifiant, Nature nature, String natureLibelle, String titre,
                         String detail, Instant survenueA, Instant saisieA, String auteur) {
    }

    @Journalise(ActeJournalise.CONSULTER_DOSSIER_DE_SANTE)
    public List<Entree> executer(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("dossier-sante.dossier.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
        return entrees(contexte, usager);
    }

    /**
     * Les sept sources lues et ordonnées, droits déjà vérifiés par l'appelant : ce cas d'utilisation, ou
     * la rubrique « dossier de santé » de la chronologie unifiée (ADR-0042), qui journalise sa propre lecture.
     */
    List<Entree> entrees(ContexteAutorisation contexte, IdentifiantUsager usager) {
        List<Entree> entrees = new ArrayList<>();
        ajouterLesProblemes(contexte, usager, entrees);
        ajouterLesAllergies(contexte, usager, entrees);
        ajouterLaMedication(contexte, usager, entrees);
        ajouterLesConsultations(contexte, usager, entrees);
        ajouterLesMesures(contexte, usager, entrees);
        ajouterLesAlertes(contexte, usager, entrees);
        ajouterLesSyntheses(contexte, usager, entrees);

        entrees.sort(Comparator.comparing(Entree::survenueA).reversed()
                .thenComparing(Entree::natureLibelle));
        return List.copyOf(entrees);
    }

    private void ajouterLesProblemes(ContexteAutorisation contexte, IdentifiantUsager usager,
                                     List<Entree> entrees) {
        for (ProblemeDeSante probleme : depots.problemes().duDossier(contexte, usager)) {
            entrees.add(new Entree(probleme.identifiant().toString(), Nature.PROBLEME,
                    Nature.PROBLEME.libelle(), probleme.libelle(),
                    probleme.statut().libelle(), probleme.constateA(), probleme.consigneA(),
                    probleme.consignePar()));
            // La résolution est une entrée distincte : la fondre dans la première ferait
            // disparaître de l'histoire le jour où l'épisode s'est terminé.
            probleme.resoluA().ifPresent(resoluA -> entrees.add(new Entree(
                    probleme.identifiant() + ":resolution", Nature.PROBLEME,
                    Nature.PROBLEME.libelle(), "Résolution — " + probleme.libelle(), null, resoluA,
                    resoluA, probleme.resoluPar().orElse(probleme.consignePar()))));
        }
    }

    private void ajouterLesAllergies(ContexteAutorisation contexte, IdentifiantUsager usager,
                                     List<Entree> entrees) {
        ListesDesAllergies listes = ListesDesAllergies.de(referentiels, contexte.etablissement());
        for (AllergieOuIntolerance allergie : depots.allergies().duDossier(contexte, usager)) {
            entrees.add(new Entree(allergie.identifiant().toString(), Nature.ALLERGIE,
                    Nature.ALLERGIE.libelle(), allergie.substance(),
                    "%s — %s".formatted(listes.criticite(allergie).libelles().francais(),
                            allergie.statut().libelle()),
                    allergie.consigneeA(), allergie.consigneeA(), allergie.consigneePar()));
        }
    }

    private void ajouterLaMedication(ContexteAutorisation contexte, IdentifiantUsager usager,
                                     List<Entree> entrees) {
        for (LigneDeMedication ligne : depots.medication().duDossier(contexte, usager)) {
            entrees.add(new Entree(ligne.identifiant().toString(), Nature.MEDICATION,
                    Nature.MEDICATION.libelle(), "Début — " + ligne.denominationSaisie(),
                    ligne.posologie(), ligne.debutA(), ligne.consigneeA(), ligne.consigneePar()));
            ligne.finA().ifPresent(finA -> entrees.add(new Entree(
                    ligne.identifiant() + ":arret", Nature.MEDICATION, Nature.MEDICATION.libelle(),
                    "Arrêt — " + ligne.denominationSaisie(), ligne.motifDArret().orElse(null),
                    finA, finA, ligne.arreteePar().orElse(ligne.consigneePar()))));
        }
    }

    private void ajouterLesConsultations(ContexteAutorisation contexte, IdentifiantUsager usager,
                                         List<Entree> entrees) {
        LibellesDesConsultations libelles = LibellesDesConsultations.de(referentiels, contexte.etablissement());
        for (Consultation consultation
                : depots.consultations().duDossier(contexte, usager, CONSULTATIONS_MAXIMUM)) {
            entrees.add(new Entree(consultation.identifiant().toString(), Nature.CONSULTATION,
                    Nature.CONSULTATION.libelle(),
                    "%s — %s".formatted(libelles.type(consultation.type()), consultation.motif()),
                    consultation.constat().orElse(consultation.statut().libelle()),
                    consultation.realiseeA(), consultation.consigneeA(), consultation.auteur()));
        }
    }

    private void ajouterLesMesures(ContexteAutorisation contexte, IdentifiantUsager usager,
                                   List<Entree> entrees) {
        for (Mesure mesure : depots.mesures().dernieresMesures(contexte, usager, MESURES_MAXIMUM)) {
            entrees.add(new Entree(mesure.identifiant().toString(), Nature.MESURE,
                    Nature.MESURE.libelle(), mesure.parametre().libelle(),
                    "%s %s".formatted(mesure.valeur(), mesure.unite().symbole()),
                    mesure.priseA(), mesure.recueA(), mesure.modeCollecte().libelle()));
        }
    }

    private void ajouterLesAlertes(ContexteAutorisation contexte, IdentifiantUsager usager,
                                   List<Entree> entrees) {
        for (Alerte alerte : depots.alertes().parUsager(contexte, usager, ALERTES_MAXIMUM)) {
            entrees.add(new Entree(alerte.identifiant().toString(), Nature.ALERTE,
                    Nature.ALERTE.libelle(), alerte.motif(),
                    "%s — %s".formatted(alerte.niveau().name(), alerte.etat().name()),
                    alerte.genereeA(), alerte.genereeA(), "règle " + alerte.codeRegle()));
        }
    }

    private void ajouterLesSyntheses(ContexteAutorisation contexte, IdentifiantUsager usager,
                                     List<Entree> entrees) {
        for (SyntheseClinique synthese
                : depots.syntheses().parUsager(contexte, usager, SYNTHESES_MAXIMUM)) {
            entrees.add(new Entree(synthese.identifiant().toString(), Nature.INTERPRETATION,
                    Nature.INTERPRETATION.libelle(), synthese.niveau().libelle(),
                    synthese.etatLisible(), synthese.redigeeA(), synthese.redigeeA(),
                    synthese.signature()));
        }
    }
}
