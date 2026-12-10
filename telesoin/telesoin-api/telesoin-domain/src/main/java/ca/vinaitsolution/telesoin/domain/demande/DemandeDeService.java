package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.cyclevie.CycleDeVieInvalide;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande.Changement;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande.Imputation;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande.Nature;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Demande de services adressée au soutien à domicile (critères 2.1 à 2.5 du Devis, ADR-0029).
 *
 * <p>Trois règles portent le reste :
 * <ul>
 *   <li>une demande a <strong>toujours une équipe responsable</strong> : c'est elle qui borne la portée
 *       de lecture, et une demande que nulle équipe ne porte n'est le travail de personne ;</li>
 *   <li>ses états suivent le <strong>cycle de vie configuré</strong> de l'établissement, dont elle
 *       retient la version (DYN-08) — aucun état n'est codé ici, seules leurs natures sont lues ;</li>
 *   <li>tout ce qui la change laisse une <strong>ligne d'historique</strong> imputée et horodatée,
 *       en ajout seul : c'est de là que se calculent les délais du critère 2.3.</li>
 * </ul>
 */
public final class DemandeDeService {

    static final int OBJET_MAXIMAL = 2000;
    static final int ELEMENTS_MANQUANTS_MAXIMAL = 1000;

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final Rattachements rattachements;
    private final String objet;
    private final Instant recueA;

    private IdentifiantValeur priorite;
    private Instant echeance;
    private IdentifiantEquipe equipe;
    private String intervenant;
    private String elementsManquants;
    private NatureDeDemande nature;
    private PositionDansLeCycle position;
    private Instant premiereInterventionA;
    private final List<EvenementDeDemande> nouveaux = new ArrayList<>();

    /**
     * Ce à quoi la demande est rattachée, fixé à la réception : le service demandé (référentiel des
     * services offerts), le programme et le territoire s'ils sont connus, et la provenance.
     */
    public record Rattachements(IdentifiantValeur service, Optional<IdentifiantValeur> programme,
                                Optional<String> territoire, IdentifiantValeur provenance) {

        public Rattachements {
            if (service == null || provenance == null) {
                throw new RegleMetierViolee("refus.domaine.demande.demande-nomme-service-demande-sa-provenance",
                        "Une demande nomme le service demandé et sa provenance.");
            }
            programme = programme == null ? Optional.empty() : programme;
            territoire = territoire == null ? Optional.empty()
                    : territoire.filter(code -> !code.isBlank()).map(code -> code.strip().toUpperCase());
        }
    }

    /** Ce qu'il faut pour recevoir une demande, en un objet — la signature resterait sinon illisible. */
    public record Reception(UUID identifiant, IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                            Rattachements rattachements, Priorisation priorisation, String objet,
                            String elementsManquants, IdentifiantEquipe equipe, Instant recueA) {
    }

    /** Priorité retenue, et échéance de traitement si l'établissement en fixe une. */
    public record Priorisation(IdentifiantValeur priorite, Instant echeance) {

        public Priorisation {
            if (priorite == null) {
                throw new RegleMetierViolee("refus.domaine.demande.demande-porte-toujours-priorite",
                        "Une demande porte toujours une priorité.");
            }
        }
    }

    /** Qui fait le geste, quand, et sous quel identifiant de ligne d'historique. */
    public record Acte(UUID ligne, String auteur, Instant maintenant) {

        public Acte {
            Objects.requireNonNull(ligne, "ligne");
            Objects.requireNonNull(maintenant, "maintenant");
        }

        Imputation imputation(Instant survenueA) {
            return new Imputation(auteur, survenueA, maintenant);
        }
    }

    /** État relu de la persistance. */
    public record EtatPersiste(Priorisation priorisation, IdentifiantEquipe equipe, String intervenant,
                               String elementsManquants, NatureDeDemande nature, PositionDansLeCycle position,
                               Instant premiereInterventionA) {
    }

    private DemandeDeService(UUID identifiant, IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                             Rattachements rattachements, String objet, Instant recueA) {
        this.identifiant = Objects.requireNonNull(identifiant, "identifiant");
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-porte-toujours-son-usager-son",
                    "Une demande porte toujours son usager et son établissement.");
        }
        this.usager = usager;
        this.etablissement = etablissement;
        this.rattachements = Objects.requireNonNull(rattachements, "rattachements");
        this.objet = exigerObjet(objet);
        this.recueA = Objects.requireNonNull(recueA, "recueA");
    }

    /**
     * Reçoit la demande dans l'état initial du cycle en vigueur, dont elle retient la version.
     *
     * <p>La réception est le premier jalon du critère 2.3 : elle est datée du moment où la demande est
     * parvenue, qui peut précéder sa saisie, jamais la suivre.
     */
    public static DemandeDeService recevoir(Reception reception, DefinitionDeCycleDeVie cycle, Acte acte) {
        Objects.requireNonNull(reception, "reception");
        if (reception.recueA() == null || reception.recueA().isAfter(acte.maintenant())) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-recue-plus-tard-moment-consigne",
                    "Une demande est reçue au plus tard au moment où on la consigne.");
        }
        DemandeDeService demande = new DemandeDeService(reception.identifiant(), reception.usager(),
                reception.etablissement(), reception.rattachements(), reception.objet(), reception.recueA());
        demande.fixerPriorisation(reception.priorisation());
        demande.equipe = exigerEquipe(reception.equipe());
        demande.elementsManquants = exigerElementsManquants(reception.elementsManquants());
        demande.position = PositionDansLeCycle.initiale(cycle);
        demande.nature = NatureDeDemande.valueOf(cycle.etatInitial().nature());
        demande.consigner(acte.ligne(), Nature.RECEPTION, null, Changement.AUCUN, null,
                acte.imputation(reception.recueA()));
        return demande;
    }

    public static DemandeDeService reconstituer(Reception reception, EtatPersiste persiste) {
        DemandeDeService demande = new DemandeDeService(reception.identifiant(), reception.usager(),
                reception.etablissement(), reception.rattachements(), reception.objet(), reception.recueA());
        demande.priorite = persiste.priorisation().priorite();
        demande.echeance = persiste.priorisation().echeance();
        demande.equipe = persiste.equipe();
        demande.intervenant = persiste.intervenant();
        demande.elementsManquants = persiste.elementsManquants();
        demande.nature = persiste.nature();
        demande.position = persiste.position();
        demande.premiereInterventionA = persiste.premiereInterventionA();
        return demande;
    }

    /**
     * Emprunte une transition de la version du cycle que la demande a retenue (critère 2.2).
     *
     * <p>Le motif est exigé quand la transition le demande, et en tout état de cause pour suspendre,
     * refuser, fermer, annuler ou rouvrir : ce sont les gestes que le Devis veut motivés et que
     * l'équipe relira. La permission de la transition est vérifiée par le cas d'utilisation, qui
     * connaît la personne.
     */
    public void transiter(DefinitionDeCycleDeVie cycle, String codeTransition, String motif, Acte acte) {
        if (cycle.version() != position.version()) {
            throw new CycleDeVieInvalide("refus.domaine.demande.demande-suit-version-cycle-non",
                    "La demande suit la version {{version}} de son cycle, non la {{version2}}.",
                    ParametreDeRefus.nombre("version", position.version()),
                    ParametreDeRefus.nombre("version2", cycle.version()));
        }
        TransitionDuCycle transition = cycle.transition(codeTransition, position.etat());
        NatureDeDemande arrivee = NatureDeDemande.valueOf(cycle.etat(transition.vers()).nature());
        boolean motifIndispensable = transition.motifExige() || nature.estClose()
                || arrivee == NatureDeDemande.EN_ATTENTE || arrivee.estClose();
        if (motifIndispensable && estVide(motif)) {
            throw new RegleMetierViolee("refus.domaine.demande.exige-motif-sans-lui-equipe-saura-pourquoi",
                    "« {{transition}} » exige un motif : sans lui, l'équipe ne saura pas pourquoi.",
                    ParametreDeRefus.texte("transition", String.valueOf(transition.libelle())));
        }
        position = new PositionDansLeCycle(transition.vers(), position.version());
        nature = arrivee;
        consigner(acte.ligne(), Nature.TRANSITION, transition.code(), Changement.AUCUN, motif,
                acte.imputation(acte.maintenant()));
    }

    /**
     * Confie la demande à un intervenant de son équipe, ou la rend à l'équipe seule (critère 2.2).
     * Assigner une première fois est un jalon; réassigner exige un motif, que lira la personne qui
     * reprend la demande.
     */
    public void assigner(String nouvelIntervenant, String motif, Acte acte) {
        exigerOuverte(() -> new RegleMetierViolee("refus.domaine.demande.demande-close-ne-change-plus-de-porteur",
                "Une demande close ne change plus de porteur."));
        Changement changement = new Changement(intervenant, nouvelIntervenant);
        if (changement.estNul()) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-deja-confiee-porteur-rien-reassigne",
                    "La demande est déjà confiée à ce porteur : rien n'est réassigné.");
        }
        if (intervenant != null && estVide(motif)) {
            throw new RegleMetierViolee("refus.domaine.demande.reassignation-exige-motif",
                    "La réassignation exige un motif.");
        }
        intervenant = changement.apres();
        consigner(acte.ligne(), Nature.ASSIGNATION, null, changement, motif, acte.imputation(acte.maintenant()));
    }

    /** Change la priorité, avec son motif : une priorité qui change sans raison écrite ne se défend pas. */
    public void prioriser(IdentifiantValeur nouvelle, String motif, Acte acte) {
        exigerOuverte(() -> new RegleMetierViolee("refus.domaine.demande.demande-close-ne-change-plus-de-priorite",
                "Une demande close ne change plus de priorité."));
        Objects.requireNonNull(nouvelle, "priorité");
        if (nouvelle.equals(priorite)) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-deja-priorite",
                    "La demande a déjà cette priorité.");
        }
        exigerMotif(motif, () -> new RegleMetierViolee("refus.domaine.demande.changement-de-priorite-exige-motif",
                "Le changement de priorité exige un motif."));
        Changement changement = new Changement(priorite.valeur().toString(), nouvelle.valeur().toString());
        priorite = nouvelle;
        consigner(acte.ligne(), Nature.PRIORISATION, null, changement, motif, acte.imputation(acte.maintenant()));
    }

    /** Fixe, reporte ou retire l'échéance de traitement, avec son motif. */
    public void reporter(Instant nouvelleEcheance, String motif, Acte acte) {
        exigerOuverte(() -> new RegleMetierViolee("refus.domaine.demande.demande-close-n-a-plus-d-echeance",
                "Une demande close n'a plus d'échéance à tenir."));
        Changement changement = new Changement(Objects.toString(echeance, null), Objects.toString(nouvelleEcheance, null));
        if (changement.estNul()) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-deja-echeance",
                    "La demande a déjà cette échéance.");
        }
        exigerMotif(motif, () -> new RegleMetierViolee("refus.domaine.demande.report-echeance-exige-motif",
                "Le report d'une échéance exige un motif."));
        fixerPriorisation(new Priorisation(priorite, nouvelleEcheance));
        consigner(acte.ligne(), Nature.ECHEANCE, null, changement, motif, acte.imputation(acte.maintenant()));
    }

    /**
     * Note ce qui manque pour traiter la demande, ou constate qu'elle est complète (texte vide) :
     * une demande incomplète paraît comme telle dans la file (critère 2.1).
     */
    public void completer(String manquants, Acte acte) {
        exigerOuverte(() -> new RegleMetierViolee("refus.domaine.demande.demande-close-ne-se-complete-plus",
                "Une demande close ne se complète plus."));
        Changement changement = new Changement(elementsManquants, exigerElementsManquants(manquants));
        if (changement.estNul()) {
            throw new RegleMetierViolee("refus.domaine.demande.rien-change-completude-demande",
                    "Rien ne change à la complétude de la demande.");
        }
        elementsManquants = changement.apres();
        consigner(acte.ligne(), Nature.COMPLETUDE, null, changement, null, acte.imputation(acte.maintenant()));
    }

    /**
     * Déclare la date de la première intervention auprès de l'usager (jalon du critère 2.3).
     *
     * <p>Déclarée à la main tant qu'aucune intervention planifiée ne se rattache à une demande
     * (ADR-0029) : une seule fois, entre la réception et l'instant où on la consigne.
     */
    public void declarerPremiereIntervention(Instant le, Acte acte) {
        if (nature == NatureDeDemande.ANNULEE) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-annulee-donne-lieu-aucune-intervention",
                    "Une demande annulée n'a donné lieu à aucune intervention.");
        }
        if (premiereInterventionA != null) {
            throw new RegleMetierViolee("refus.domaine.demande.premiere-intervention-demande-deja-declaree",
                    "La première intervention de cette demande est déjà déclarée.");
        }
        if (le == null || le.isBefore(recueA) || le.isAfter(acte.maintenant())) {
            throw new RegleMetierViolee("refus.domaine.demande.premiere-intervention-situe-entre-reception",
                    "La première intervention se situe entre la réception et maintenant.");
        }
        premiereInterventionA = le;
        consigner(acte.ligne(), Nature.PREMIERE_INTERVENTION, null, new Changement(null, le.toString()), null,
                acte.imputation(le));
    }

    /**
     * Constate la première intervention d'après le premier service rendu rattaché à la demande (critère 2.3,
     * ADR-0043) : sans déclaration à la main. Le jalon ne se pose qu'une fois — déjà posé, à la main ou par
     * un service antérieur, il reste —, jamais sur une demande annulée, ni avant sa réception.
     *
     * @return vrai si le jalon vient d'être posé
     */
    public boolean constaterPremiereIntervention(Instant debut, Acte acte) {
        if (nature == NatureDeDemande.ANNULEE || premiereInterventionA != null || debut == null
                || debut.isBefore(recueA) || debut.isAfter(acte.maintenant())) {
            return false;
        }
        premiereInterventionA = debut;
        consigner(acte.ligne(), Nature.PREMIERE_INTERVENTION, null, new Changement(null, debut.toString()), null,
                acte.imputation(debut));
        return true;
    }

    /**
     * Confie la demande à une autre équipe, au terme d'une orientation acceptée (critère 2.4). Son
     * intervenant, qui était de l'ancienne équipe, ne la porte plus.
     */
    public void confierA(IdentifiantEquipe nouvelleEquipe, String motif, Acte acte) {
        exigerOuverte(() -> new RegleMetierViolee("refus.domaine.demande.demande-close-ne-s-oriente-plus",
                "Une demande close ne s'oriente plus."));
        Changement changement = new Changement(equipe.valeur().toString(),
                exigerEquipe(nouvelleEquipe).valeur().toString());
        if (changement.estNul()) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-releve-deja-equipe",
                    "La demande relève déjà de cette équipe.");
        }
        equipe = nouvelleEquipe;
        intervenant = null;
        consigner(acte.ligne(), Nature.ORIENTATION, null, changement, motif, acte.imputation(acte.maintenant()));
    }

    /**
     * Vrai si la demande paraît dans cette catégorie de la file (critère 2.1). La définition fait foi
     * pour la requête du dépôt, qui la traduit en clause : les deux sont éprouvées l'une contre l'autre.
     *
     * @param urgente vrai si la priorité de la demande porte l'attribut « urgente »
     */
    public boolean relevDe(CategorieDeFile categorie, Instant maintenant, boolean urgente) {
        if (nature.estClose()) {
            return false;
        }
        return switch (categorie) {
            case NOUVELLES -> nature == NatureDeDemande.NOUVELLE;
            case URGENTES -> urgente;
            case INCOMPLETES -> estIncomplete();
            case ASSIGNEES -> intervenant != null;
            case EN_ATTENTE -> nature == NatureDeDemande.EN_ATTENTE;
            case ECHUES -> estEchueA(maintenant);
            case OUVERTES -> true;
        };
    }

    public boolean estEchueA(Instant maintenant) {
        return !nature.estClose() && echeance != null && echeance.isBefore(maintenant);
    }

    public boolean estIncomplete() {
        return elementsManquants != null;
    }

    /** Les lignes d'historique produites depuis la réception ou la relecture, à ajouter dans l'ordre. */
    public List<EvenementDeDemande> nouveauxEvenements() {
        return List.copyOf(nouveaux);
    }

    private void consigner(UUID ligne, Nature quoi, String transition, Changement changement, String motif,
                           Imputation imputation) {
        nouveaux.add(new EvenementDeDemande(ligne, quoi, position.etat(), nature, transition, position.version(),
                changement, motif, imputation));
    }

    private void fixerPriorisation(Priorisation priorisation) {
        Objects.requireNonNull(priorisation, "priorisation");
        if (priorisation.echeance() != null && !priorisation.echeance().isAfter(recueA)) {
            throw new RegleMetierViolee("refus.domaine.demande.echeance-suit-reception-demande",
                    "L'échéance suit la réception de la demande.");
        }
        priorite = priorisation.priorite();
        echeance = priorisation.echeance();
    }

    private void exigerOuverte(Supplier<RegleMetierViolee> refus) {
        if (nature.estClose()) {
            throw refus.get();
        }
    }

    private static void exigerMotif(String motif, Supplier<RegleMetierViolee> refus) {
        if (estVide(motif)) {
            throw refus.get();
        }
    }

    private static boolean estVide(String texte) {
        return texte == null || texte.isBlank();
    }

    private static IdentifiantEquipe exigerEquipe(IdentifiantEquipe equipe) {
        if (equipe == null) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-releve-toujours-equipe-sans-travail",
                    "Une demande relève toujours d'une équipe : sans elle, elle n'est le travail "
                    + "de personne.");
        }
        return equipe;
    }

    private static String exigerObjet(String objet) {
        if (estVide(objet)) {
            throw new RegleMetierViolee("refus.domaine.demande.objet-demande-obligatoire-demande",
                    "L'objet de la demande est obligatoire : ce qui est demandé, pour qui.");
        }
        if (objet.strip().length() > OBJET_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.demande.objet-demande-tient-caracteres",
                    "L'objet d'une demande tient en {{objetMaximal}} caractères.",
                    ParametreDeRefus.texte("objetMaximal", String.valueOf(OBJET_MAXIMAL)));
        }
        return objet.strip();
    }

    private static String exigerElementsManquants(String manquants) {
        if (estVide(manquants)) {
            return null;
        }
        if (manquants.strip().length() > ELEMENTS_MANQUANTS_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.demande.elements-manquants-tiennent-caracteres",
                    "Les éléments manquants tiennent en {{elementsManquantsMaximal}} caractères.",
                    ParametreDeRefus.texte("elementsManquantsMaximal", String.valueOf(ELEMENTS_MANQUANTS_MAXIMAL)));
        }
        return manquants.strip();
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantUsager usager() {
        return usager;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public Rattachements rattachements() {
        return rattachements;
    }

    public String objet() {
        return objet;
    }

    public Instant recueA() {
        return recueA;
    }

    public IdentifiantValeur priorite() {
        return priorite;
    }

    public Optional<Instant> echeance() {
        return Optional.ofNullable(echeance);
    }

    public IdentifiantEquipe equipe() {
        return equipe;
    }

    public Optional<String> intervenant() {
        return Optional.ofNullable(intervenant);
    }

    public Optional<String> elementsManquants() {
        return Optional.ofNullable(elementsManquants);
    }

    public NatureDeDemande nature() {
        return nature;
    }

    public PositionDansLeCycle position() {
        return position;
    }

    public Optional<Instant> premiereInterventionA() {
        return Optional.ofNullable(premiereInterventionA);
    }
}
