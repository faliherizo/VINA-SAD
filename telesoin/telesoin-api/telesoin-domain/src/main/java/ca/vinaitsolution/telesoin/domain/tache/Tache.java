package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.cyclevie.CycleDeVieInvalide;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Tâche de suivi rattachée à un usager (section 8 : « la gestion des tâches et des suivis »).
 *
 * <p>Décision d'architecture AD-25. Deux règles portent tout le reste :
 *
 * <ul>
 *   <li>une tâche a <strong>toujours un porteur</strong> — un intervenant nommé, ou à défaut une
 *       équipe. Une tâche assignée à personne est une tâche que personne ne fait, et elle encombre
 *       la liste de tous en n'étant le problème d'aucun ;</li>
 *   <li>une tâche ne se supprime pas, elle s'<strong>annule avec un motif</strong>. C'est la même
 *       raison qui interdit d'effacer une note d'intervention : la trace de ce qui a été écarté fait
 *       partie du dossier.</li>
 * </ul>
 */
public final class Tache {

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final OrigineTache origine;
    private final UUID faitDeclencheur;
    private final String creePar;
    private final Instant creeeA;

    private String libelle;
    private Instant echeance;
    private String assigneA;
    private IdentifiantEquipe equipeAssignee;
    private EtatTache etat;
    private PositionDansLeCycle position;
    private String motifDeCloture;
    private String cloturePar;
    private Instant clotureeA;
    /**
     * Les pas faits depuis l'ouverture ou la relecture de la tâche, à conserver. L'historique
     * antérieur reste en base, en ajout seul : la tâche n'a pas à le charger pour avancer.
     */
    private final List<TransitionDeTache> transitionsEmpruntees = new ArrayList<>();

    private Tache(UUID identifiant, IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                  OrigineTache origine, UUID faitDeclencheur, String creePar, Instant creeeA) {
        this.identifiant = identifiant;
        this.usager = usager;
        this.etablissement = etablissement;
        this.origine = origine;
        this.faitDeclencheur = faitDeclencheur;
        this.creePar = creePar;
        this.creeeA = creeeA;
    }

    /** Ce qu'il faut pour créer une tâche, en un objet — la signature resterait sinon illisible. */
    public record Ouverture(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                            String libelle, Instant echeance, String assigneA,
                            IdentifiantEquipe equipeAssignee, OrigineTache origine,
                            UUID faitDeclencheur, String creePar) {
    }

    /** Ouvre la tâche dans l'état initial du cycle en vigueur, dont elle retient la version (DYN-08). */
    public static Tache ouvrir(Ouverture ouverture, DefinitionDeCycleDeVie cycle, Instant maintenant) {
        Objects.requireNonNull(ouverture, "ouverture");
        if (ouverture.usager() == null || ouverture.etablissement() == null) {
            throw new RegleMetierViolee("refus.domaine.tache.tache-porte-toujours-son-usager-son",
                    "Une tâche porte toujours son usager et son établissement.");
        }
        if (ouverture.creePar() == null || ouverture.creePar().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.tache.creation-tache-toujours-imputable",
                    "La création d'une tâche est toujours imputable.");
        }
        Tache tache = new Tache(UUID.randomUUID(), ouverture.usager(), ouverture.etablissement(),
                ouverture.origine() == null ? OrigineTache.MANUELLE : ouverture.origine(),
                ouverture.faitDeclencheur(), ouverture.creePar(), maintenant);
        tache.renommer(ouverture.libelle());
        tache.reporterA(ouverture.echeance());
        tache.assigner(ouverture.assigneA(), ouverture.equipeAssignee());
        tache.position = PositionDansLeCycle.initiale(cycle);
        tache.etat = EtatTache.valueOf(cycle.etatInitial().nature());
        tache.transitionsEmpruntees.add(TransitionDeTache.origine(tache.position.etat(), cycle.version(),
                tache.creePar, maintenant));
        return tache;
    }

    /** Reconstitution depuis la persistance. */
    public record EtatPersisteTache(EtatTache etat, PositionDansLeCycle position, String libelle,
                                    Instant echeance, String assigneA, IdentifiantEquipe equipeAssignee,
                                    Cloture cloture) {
    }

    /** Qui a clos la tâche, quand, et pourquoi s'il s'agit d'une annulation. */
    public record Cloture(String motif, String par, Instant le) {

        public static final Cloture AUCUNE = new Cloture(null, null, null);
    }

    /**
     * Une demande de transition : son code, le motif s'il est exigé, son auteur, son instant et, pour
     * l'achèvement, la note de réalisation (Devis 5.7).
     */
    public record Passage(String transition, String motif, String auteur, Instant maintenant,
                          NoteDeRealisation realisation) {

        /** Un passage qui n'achève pas la tâche : aucune note de réalisation. */
        public Passage(String transition, String motif, String auteur, Instant maintenant) {
            this(transition, motif, auteur, maintenant, null);
        }
    }

    /**
     * Une demande de réassignation : à quel intervenant confier la tâche — aucun pour la rendre à son
     * équipe —, pourquoi, par qui et quand.
     */
    public record Reassignation(String intervenant, String motif, String auteur, Instant maintenant) {
    }

    public static Tache reconstituer(UUID identifiant, IdentifiantUsager usager,
                                     IdentifiantEtablissement etablissement, OrigineTache origine,
                                     UUID faitDeclencheur, String creePar, Instant creeeA,
                                     EtatPersisteTache persiste) {
        Tache tache = new Tache(identifiant, usager, etablissement, origine, faitDeclencheur,
                creePar, creeeA);
        tache.etat = persiste.etat();
        tache.position = persiste.position();
        tache.libelle = persiste.libelle();
        tache.echeance = persiste.echeance();
        tache.assigneA = persiste.assigneA();
        tache.equipeAssignee = persiste.equipeAssignee();
        tache.motifDeCloture = persiste.cloture().motif();
        tache.cloturePar = persiste.cloture().par();
        tache.clotureeA = persiste.cloture().le();
        return tache;
    }

    public void renommer(String nouveauLibelle) {
        if (nouveauLibelle == null || nouveauLibelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.tache.libelle-tache-obligatoire",
                    "Le libellé de la tâche est obligatoire.");
        }
        if (nouveauLibelle.length() > 500) {
            throw new RegleMetierViolee("refus.domaine.tache.libelle-tache-peut-depasser-500-caracteres",
                    "Le libellé d'une tâche ne peut pas dépasser 500 caractères.");
        }
        libelle = nouveauLibelle.trim();
    }

    public void reporterA(Instant nouvelleEcheance) {
        if (nouvelleEcheance == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.tache.tache-sans-echeance-remonte-jamais-liste", "Une tâche sans échéance ne remonte jamais dans la liste : l'échéance est requise.");
        }
        echeance = nouvelleEcheance;
    }

    /**
     * Privée depuis que la réassignation est tracée : un changement de porteur passe par
     * {@link #reassigner}, qui le consigne, et ne peut plus se faire en silence.
     */
    private void assigner(String intervenant, IdentifiantEquipe equipe) {
        boolean sansIntervenant = intervenant == null || intervenant.isBlank();
        if (sansIntervenant && equipe == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.tache.tache-doit-etre-portee-intervenant-defaut-equipe", "Une tâche doit être portée par un intervenant ou, à défaut, par une équipe.");
        }
        assigneA = sansIntervenant ? null : intervenant.trim();
        equipeAssignee = equipe;
    }

    /**
     * Confie la tâche à un autre intervenant, ou la rend à son équipe, et le consigne à l'historique
     * (Devis 2.7 et 5.5) : qui la portait, qui la porte, qui l'a décidé, quand et pourquoi.
     *
     * <p>Une réassignation silencieuse est exactement ce que le transfert de charge de cas doit
     * éviter : la personne qui reçoit une tâche en cours doit pouvoir lire d'où elle vient. Le motif
     * est exigé selon la règle de l'établissement, que le cas d'utilisation lit et passe ici.
     *
     * <p>Une tâche close ne se réassigne plus : il n'y a plus rien à reprendre, et changer son porteur
     * réécrirait après coup qui en répondait.
     */
    public void reassigner(Reassignation demande, boolean motifExige) {
        if (etat.estTerminale()) {
            throw new RegleMetierViolee("refus.domaine.tache.tache-close-change-plus-porteur-dit-repondait",
                    "Une tâche close ne change plus de porteur : il dit qui en répondait.");
        }
        if (motifExige && (demande.motif() == null || demande.motif().isBlank())) {
            throw new RegleMetierViolee("refus.domaine.tache.reassignation-exige-motif-sans-lui-personne",
                    "La réassignation exige un motif : sans lui, la personne qui reprend la "
                    + "tâche ne saura pas pourquoi elle lui revient.");
        }
        // La ligne est formée avant tout changement : un motif trop long ou un porteur inchangé est
        // refusé sans que la tâche ait bougé.
        TransitionDeTache ligne = new TransitionDeTache(UUID.randomUUID(), position.etat(), position.etat(), null,
                position.version(), demande.auteur(), demande.maintenant(), demande.motif(),
                new TransitionDeTache.ChangementDePorteur(assigneA, demande.intervenant()));
        assigner(demande.intervenant(), equipeAssignee);
        transitionsEmpruntees.add(ligne);
    }

    /**
     * Emprunte une transition du cycle que la tâche a retenu (DYN-08).
     *
     * <p>Le cycle passé doit être <em>sa</em> version : la tâche ne change jamais de règles en cours
     * de route. La permission de la transition est vérifiée par le cas d'utilisation, qui connaît la
     * personne; la tâche vérifie ce qui ne dépend que d'elle.
     */
    public void transiter(DefinitionDeCycleDeVie cycle, Passage passage) {
        if (cycle.version() != position.version()) {
            throw new CycleDeVieInvalide("refus.domaine.tache.tache-suit-version-cycle-non",
                    "La tâche suit la version {{version}} de son cycle, non la {{version2}}.",
                    ParametreDeRefus.nombre("version", position.version()),
                    ParametreDeRefus.nombre("version2", cycle.version()));
        }
        TransitionDuCycle transition = cycle.transition(passage.transition(), position.etat());
        EtatTache nature = EtatTache.valueOf(cycle.etat(transition.vers()).nature());
        String motif = passage.motif() == null || passage.motif().isBlank() ? null : passage.motif().trim();
        // L'annulation exige un motif quelle que soit la configuration : sans lui, l'équipe ne saura
        // pas si le travail a été écarté ou oublié.
        if (motif == null && (transition.motifExige() || nature == EtatTache.ANNULEE)) {
            throw new RegleMetierViolee("refus.domaine.tache.exige-motif-sans-lui-equipe-saura-si",
                    "« {{transition}} » exige un motif : sans lui, l'équipe ne saura pas si le travail a été écarté ou oublié.",
                    ParametreDeRefus.texte("transition", String.valueOf(transition.libelle())));
        }
        NoteDeRealisation realisation = realisationDe(nature, transition, passage);
        transitionsEmpruntees.add(new TransitionDeTache(UUID.randomUUID(), position.etat(), transition.vers(),
                transition.code(), position.version(), passage.auteur(), passage.maintenant(), motif, null,
                realisation));
        position = new PositionDansLeCycle(transition.vers(), position.version());
        etat = nature;
        if (nature.estTerminale()) {
            motifDeCloture = motif;
            cloturePar = passage.auteur();
            clotureeA = passage.maintenant();
        }
    }

    /**
     * La note qui documente la réalisation (Devis 5.7, ADR-0052) : exigée de la transition qui achève
     * la tâche — nature « Faite » —, refusée de toute autre.
     *
     * <p>Exigée parce qu'une tâche « Faite » sans rien dire de ce qui a été fait oblige la personne
     * suivante à refaire l'appel pour le savoir; refusée ailleurs parce qu'une annulation ou un
     * démarrage n'ont rien réalisé. La réalisation ne peut pas être datée après le passage : ce qui
     * n'a pas encore eu lieu ne se documente pas.
     */
    private static NoteDeRealisation realisationDe(EtatTache nature, TransitionDuCycle transition,
                                                   Passage passage) {
        NoteDeRealisation note = passage.realisation();
        if (nature != EtatTache.FAITE) {
            if (note != null) {
                throw new RegleMetierViolee("refus.domaine.tache.acheve-tache-seule-realisation-documente",
                        "« {{transition}} » n'achève pas la tâche : seule la réalisation se documente.",
                        ParametreDeRefus.texte("transition", String.valueOf(transition.libelle())));
            }
            return null;
        }
        if (note == null) {
            throw new RegleMetierViolee("refus.domaine.tache.acheve-tache-documentez-realisation-constat-besoin-duree",
                    "« {{transition}} » achève la tâche : documentez sa réalisation (constat, et au besoin durée et moment).",
                    ParametreDeRefus.texte("transition", String.valueOf(transition.libelle())));
        }
        if (note.estPosterieureA(passage.maintenant())) {
            throw new RegleMetierViolee("refus.domaine.tache.realisation-peut-etre-datee-futur",
                    "La réalisation ne peut pas être datée dans le futur.");
        }
        return note;
    }

    /**
     * Les pas faits depuis l'ouverture ou la relecture, dans l'ordre : ce que l'enregistrement doit
     * ajouter à l'historique s'il ne l'a pas déjà fait (DYN-08).
     */
    public List<TransitionDeTache> transitionsEmpruntees() {
        return List.copyOf(transitionsEmpruntees);
    }

    public boolean estEnRetardA(Instant maintenant) {
        return !etat.estTerminale() && echeance.isBefore(maintenant);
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

    public OrigineTache origine() {
        return origine;
    }

    public Optional<UUID> faitDeclencheur() {
        return Optional.ofNullable(faitDeclencheur);
    }

    public String libelle() {
        return libelle;
    }

    public Instant echeance() {
        return echeance;
    }

    public Optional<String> assigneA() {
        return Optional.ofNullable(assigneA);
    }

    public Optional<IdentifiantEquipe> equipeAssignee() {
        return Optional.ofNullable(equipeAssignee);
    }

    public EtatTache etat() {
        return etat;
    }

    public PositionDansLeCycle position() {
        return position;
    }

    public Optional<String> motifDeCloture() {
        return Optional.ofNullable(motifDeCloture);
    }

    public Optional<String> cloturePar() {
        return Optional.ofNullable(cloturePar);
    }

    public Optional<Instant> clotureeA() {
        return Optional.ofNullable(clotureeA);
    }

    public String creePar() {
        return creePar;
    }

    public Instant creeeA() {
        return creeeA;
    }
}
