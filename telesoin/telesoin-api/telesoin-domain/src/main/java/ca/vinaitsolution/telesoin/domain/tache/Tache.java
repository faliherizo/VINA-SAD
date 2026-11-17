package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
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
    private String motifDeCloture;
    private String cloturePar;
    private Instant clotureeA;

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

    public static Tache ouvrir(Ouverture ouverture, Instant maintenant) {
        Objects.requireNonNull(ouverture, "ouverture");
        if (ouverture.usager() == null || ouverture.etablissement() == null) {
            throw new RegleMetierViolee("Une tâche porte toujours son usager et son établissement.");
        }
        if (ouverture.creePar() == null || ouverture.creePar().isBlank()) {
            throw new RegleMetierViolee("La création d'une tâche est toujours imputable.");
        }
        Tache tache = new Tache(UUID.randomUUID(), ouverture.usager(), ouverture.etablissement(),
                ouverture.origine() == null ? OrigineTache.MANUELLE : ouverture.origine(),
                ouverture.faitDeclencheur(), ouverture.creePar(), maintenant);
        tache.renommer(ouverture.libelle());
        tache.reporterA(ouverture.echeance());
        tache.assigner(ouverture.assigneA(), ouverture.equipeAssignee());
        tache.etat = EtatTache.A_FAIRE;
        return tache;
    }

    /** Reconstitution depuis la persistance. */
    public record EtatPersisteTache(EtatTache etat, String libelle, Instant echeance, String assigneA,
                                    IdentifiantEquipe equipeAssignee, String motifDeCloture,
                                    String cloturePar, Instant clotureeA) {
    }

    public static Tache reconstituer(UUID identifiant, IdentifiantUsager usager,
                                     IdentifiantEtablissement etablissement, OrigineTache origine,
                                     UUID faitDeclencheur, String creePar, Instant creeeA,
                                     EtatPersisteTache persiste) {
        Tache tache = new Tache(identifiant, usager, etablissement, origine, faitDeclencheur,
                creePar, creeeA);
        tache.etat = persiste.etat();
        tache.libelle = persiste.libelle();
        tache.echeance = persiste.echeance();
        tache.assigneA = persiste.assigneA();
        tache.equipeAssignee = persiste.equipeAssignee();
        tache.motifDeCloture = persiste.motifDeCloture();
        tache.cloturePar = persiste.cloturePar();
        tache.clotureeA = persiste.clotureeA();
        return tache;
    }

    public void renommer(String nouveauLibelle) {
        if (nouveauLibelle == null || nouveauLibelle.isBlank()) {
            throw new RegleMetierViolee("Le libellé de la tâche est obligatoire.");
        }
        if (nouveauLibelle.length() > 500) {
            throw new RegleMetierViolee("Le libellé d'une tâche ne peut pas dépasser 500 caractères.");
        }
        libelle = nouveauLibelle.trim();
    }

    public void reporterA(Instant nouvelleEcheance) {
        if (nouvelleEcheance == null) {
            throw new RegleMetierViolee(
                    "Une tâche sans échéance ne remonte jamais dans la liste : l'échéance est requise.");
        }
        echeance = nouvelleEcheance;
    }

    public void assigner(String intervenant, IdentifiantEquipe equipe) {
        boolean sansIntervenant = intervenant == null || intervenant.isBlank();
        if (sansIntervenant && equipe == null) {
            throw new RegleMetierViolee(
                    "Une tâche doit être portée par un intervenant ou, à défaut, par une équipe.");
        }
        assigneA = sansIntervenant ? null : intervenant.trim();
        equipeAssignee = equipe;
    }

    public void demarrer() {
        exigerOuverte("démarrer");
        etat = EtatTache.EN_COURS;
    }

    public void terminer(String auteur, Instant maintenant) {
        exigerOuverte("terminer");
        etat = EtatTache.FAITE;
        cloturePar = auteur;
        clotureeA = maintenant;
    }

    public void annuler(String motif, String auteur, Instant maintenant) {
        exigerOuverte("annuler");
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee(
                    "Annuler une tâche exige un motif : sans lui, l'équipe ne saura pas si le travail "
                            + "a été écarté ou oublié.");
        }
        etat = EtatTache.ANNULEE;
        motifDeCloture = motif.trim();
        cloturePar = auteur;
        clotureeA = maintenant;
    }

    private void exigerOuverte(String action) {
        if (etat != null && etat.estTerminale()) {
            throw new RegleMetierViolee(
                    "Impossible de %s une tâche déjà %s.".formatted(action, etat.libelle().toLowerCase()));
        }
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
