package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.libelle.PhraseRedigee;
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
import java.util.Map;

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

    private static final int CONSULTATIONS_MAXIMUM = 30;

    private final Depots depots;
    private final PorteeDuDossier portee;
    private final ConsulterLesReferentiels referentiels;

    public ConsulterLaChronologie(Depots depots, PorteeDuDossier portee, ConsulterLesReferentiels referentiels) {
        this.referentiels = referentiels;
        this.depots = depots;
        this.portee = portee;
    }

    /**
     * Les sources de la chronologie, regroupées : celles du dossier de santé, et les volets que versent les modules
     * facultatifs s'ils sont offerts (ADR-0166).
     */
    public record Depots(DepotProblemes problemes, DepotAllergies allergies,
                         DepotMedication medication, DepotConsultations consultations,
                         VoletsFacultatifsDeLaChronologie facultatifs) {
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
                         String detail, Instant survenueA, Instant saisieA, String auteur,
                         PhraseRedigee titreRedige) {

        /** Une entrée dont le titre est une donnée (un libellé, une substance), et non une phrase composée. */
        public Entree(String identifiant, Nature nature, String natureLibelle, String titre, String detail,
                      Instant survenueA, Instant saisieA, String auteur) {
            this(identifiant, nature, natureLibelle, titre, detail, survenueA, saisieA, auteur, null);
        }

        /**
         * Une entrée dont le titre est composé : {@code titre} en porte le français, mot pour mot, et
         * {@code titreRedige} la clé et les données, pour que la frontière web le rende dans la langue du lecteur.
         */
        static Entree composee(String identifiant, Nature nature, PhraseRedigee titre, String detail,
                               Instant survenueA, String auteur) {
            return new Entree(identifiant, nature, nature.libelle(), titre.enFrancais(), detail, survenueA,
                    survenueA, auteur, titre);
        }
    }

    /**
     * Les titres que la chronologie compose, par clé ({@code valeur_<langue>.properties}) : le français est celui
     * que l'écran a toujours montré; la frontière web le confronte, mot pour mot, au fichier français.
     */
    public static final Map<String, String> TITRES_COMPOSES = Map.of(
            "phrase.chronologie.resolution", "Résolution — {{probleme}}",
            "phrase.chronologie.debut", "Début — {{medicament}}",
            "phrase.chronologie.arret", "Arrêt — {{medicament}}");

    private static PhraseRedigee titre(String cle, String parametre, String valeur) {
        return PhraseRedigee.de(cle, TITRES_COMPOSES.get(cle), parametre, valeur);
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
        return assembler(contexte, usager, new Volets(
                depots.consultations().duDossier(contexte, usager, CONSULTATIONS_MAXIMUM),
                depots.facultatifs().recentes(contexte, usager)));
    }

    /**
     * Les sept sources lues <strong>entières</strong>, page après page, sans les plafonds de l'écran (ADR-0130) :
     * l'export du dossier emporte toutes les consultations, mesures, alertes et synthèses. Droits déjà vérifiés par
     * l'appelant, comme pour {@link #entrees}.
     */
    List<Entree> toutesLesEntrees(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return assembler(contexte, usager, new Volets(
                LectureDUneRubrique.parPages(page -> depots.consultations().duDossierParPage(contexte, usager, page)),
                depots.facultatifs().toutes(contexte, usager)));
    }

    /** Les volets que l'écran plafonne, lus selon l'usage : plafonnés à l'écran, entiers à l'export. */
    private record Volets(List<Consultation> consultations, List<Entree> facultatives) {
    }

    private List<Entree> assembler(ContexteAutorisation contexte, IdentifiantUsager usager, Volets volets) {
        List<Entree> entrees = new ArrayList<>();
        ajouterLesProblemes(contexte, usager, entrees);
        ajouterLesAllergies(contexte, usager, entrees);
        ajouterLaMedication(contexte, usager, entrees);
        ajouterLesConsultations(contexte, volets.consultations(), entrees);
        entrees.addAll(volets.facultatives());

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
            probleme.resoluA().ifPresent(resoluA -> entrees.add(Entree.composee(
                    probleme.identifiant() + ":resolution", Nature.PROBLEME,
                    titre("phrase.chronologie.resolution", "probleme", probleme.libelle()), null, resoluA,
                    probleme.resoluPar().orElse(probleme.consignePar()))));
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
            PhraseRedigee debut = titre("phrase.chronologie.debut", "medicament", ligne.denominationSaisie());
            entrees.add(new Entree(ligne.identifiant().toString(), Nature.MEDICATION,
                    Nature.MEDICATION.libelle(), debut.enFrancais(),
                    ligne.posologie(), ligne.debutA(), ligne.consigneeA(), ligne.consigneePar(), debut));
            ligne.finA().ifPresent(finA -> entrees.add(Entree.composee(
                    ligne.identifiant() + ":arret", Nature.MEDICATION,
                    titre("phrase.chronologie.arret", "medicament", ligne.denominationSaisie()),
                    ligne.motifDArret().orElse(null), finA, ligne.arreteePar().orElse(ligne.consigneePar()))));
        }
    }

    private void ajouterLesConsultations(ContexteAutorisation contexte, List<Consultation> consultations,
                                         List<Entree> entrees) {
        LibellesDesConsultations libelles = LibellesDesConsultations.de(referentiels, contexte.etablissement());
        for (Consultation consultation : consultations) {
            entrees.add(new Entree(consultation.identifiant().toString(), Nature.CONSULTATION,
                    Nature.CONSULTATION.libelle(),
                    "%s — %s".formatted(libelles.type(consultation.type()), consultation.motif()),
                    consultation.constat().orElse(consultation.statut().libelle()),
                    consultation.realiseeA(), consultation.consigneeA(), consultation.auteur()));
        }
    }
}
