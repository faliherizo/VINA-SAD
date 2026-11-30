package ca.vinaitsolution.telesoin.domain.suivi;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Épisode de suivi d'un usager : de l'activation à la clôture, avec son équipe responsable, l'historique complet de
 * ses états et, pour un télésuivi, son protocole. Sans protocole, c'est la prise en charge du soutien à domicile
 * (ADR-0166).
 *
 * <p>Un usager peut enchaîner plusieurs épisodes — un suivi postopératoire, puis un suivi de maladie
 * chronique. L'invariante centrale est qu'un usager ne peut avoir <strong>qu'un seul épisode
 * actif</strong> à la fois : deux protocoles concurrents produiraient des occurrences attendues
 * contradictoires et rendraient le taux de complétude ininterprétable.
 */
public final class EpisodeSuivi {

    private final UUID identifiant;
    private final OuvertureEpisode ouverture;
    private final Instant activeA;
    private final List<TransitionSuivi> transitions = new ArrayList<>();

    private IdentifiantEquipe equipeResponsable;
    private EtatSuivi etat = EtatSuivi.ACTIF;
    private Instant clotureA;

    private EpisodeSuivi(UUID identifiant, OuvertureEpisode ouverture, Instant activeA, String auteur) {
        this.identifiant = Objects.requireNonNull(identifiant);
        this.ouverture = Objects.requireNonNull(ouverture);
        if (activeA == null) {
            throw new RegleMetierViolee("refus.domaine.suivi.date-activation-suivi-obligatoire",
                    "La date d'activation du suivi est obligatoire.");
        }
        this.activeA = activeA;
        this.equipeResponsable = ouverture.equipeResponsable();
        this.transitions.add(new TransitionSuivi(EtatSuivi.ACTIF, activeA, auteur, "Activation du suivi"));
    }

    public static EpisodeSuivi activer(OuvertureEpisode ouverture, Instant maintenant, String auteur) {
        return new EpisodeSuivi(UUID.randomUUID(), ouverture, maintenant, auteur);
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs d'infrastructure. */
    public static EpisodeSuivi reconstituer(UUID identifiant, OuvertureEpisode ouverture,
                                            EtatPersisteEpisode etatPersiste) {
        EpisodeSuivi episode = new EpisodeSuivi(identifiant, ouverture, etatPersiste.activeA(), "systeme");
        episode.etat = Objects.requireNonNull(etatPersiste.etat());
        episode.clotureA = etatPersiste.clotureA();
        if (!etatPersiste.transitions().isEmpty()) {
            episode.transitions.clear();
            episode.transitions.addAll(etatPersiste.transitions());
        }
        return episode;
    }

    /**
     * Suspension temporaire : le suivi ne produit plus d'occurrences attendues, mais l'épisode reste
     * ouvert. Sans cet état, une hospitalisation de dix jours dégraderait artificiellement le taux de
     * transmission de l'usager et fausserait l'évaluation.
     */
    public void suspendre(String motif, String auteur, Instant maintenant) {
        if (etat != EtatSuivi.ACTIF) {
            throw new RegleMetierViolee("refus.domaine.suivi.seul-suivi-actif-peut-etre-suspendu",
                    "Seul un suivi actif peut être suspendu.");
        }
        etat = EtatSuivi.SUSPENDU;
        transitions.add(new TransitionSuivi(EtatSuivi.SUSPENDU, maintenant, auteur, motif));
    }

    public void reactiver(String auteur, Instant maintenant) {
        if (etat != EtatSuivi.SUSPENDU) {
            throw new RegleMetierViolee("refus.domaine.suivi.seul-suivi-suspendu-peut-etre-reactive",
                    "Seul un suivi suspendu peut être réactivé.");
        }
        etat = EtatSuivi.ACTIF;
        transitions.add(new TransitionSuivi(EtatSuivi.ACTIF, maintenant, auteur, "Réactivation du suivi"));
    }

    /** Clôture de l'épisode avec un motif codifié — jamais une note libre seule (question 11). */
    public void clore(EtatSuivi motif, String note, String auteur, Instant maintenant) {
        if (motif == null || !motif.estTerminal()) {
            throw new RegleMetierViolee("refus.domaine.suivi.cloture-suivi-exige-motif-terminal-codifie",
                    "La clôture d'un suivi exige un motif terminal codifié.");
        }
        if (etat.estTerminal()) {
            throw new RegleMetierViolee("refus.domaine.suivi.episode-suivi-deja-clos",
                    "Cet épisode de suivi est déjà clos.");
        }
        etat = motif;
        clotureA = maintenant;
        transitions.add(new TransitionSuivi(motif, maintenant, auteur, note));
    }

    public void reattribuer(IdentifiantEquipe nouvelleEquipe, String auteur, Instant maintenant) {
        reattribuer(nouvelleEquipe, null, auteur, maintenant);
    }

    /**
     * Réattribution motivée, par un transfert de charge (critère 5.12, ADR-0058) : l'historique de l'épisode dit
     * à quelle équipe il passe, et pourquoi.
     */
    public void reattribuer(IdentifiantEquipe nouvelleEquipe, String motif, String auteur, Instant maintenant) {
        if (etat.estTerminal()) {
            throw new RegleMetierViolee("refus.domaine.suivi.episode-clos-peut-plus-etre-reattribue",
                    "Un épisode clos ne peut plus être réattribué.");
        }
        if (nouvelleEquipe == null) {
            throw new RegleMetierViolee("refus.domaine.suivi.episode-reattribue-equipe",
                    "Un épisode se réattribue à une équipe.");
        }
        equipeResponsable = nouvelleEquipe;
        String note = "Réattribution à l'équipe " + nouvelleEquipe;
        transitions.add(new TransitionSuivi(etat, maintenant, auteur,
                motif == null || motif.isBlank() ? note : note + " — " + motif.strip()));
    }

    /** Durée effective du suivi, close ou en cours à la date fournie. */
    public Duration dureeEffective(Instant maintenant) {
        return Duration.between(activeA, clotureA != null ? clotureA : maintenant);
    }

    public boolean estInterrompu() {
        return etat.estInterruption();
    }

    public UUID identifiant() {
        return identifiant;
    }

    public OuvertureEpisode ouverture() {
        return ouverture;
    }

    public IdentifiantUsager usager() {
        return ouverture.usager();
    }

    public IdentifiantEtablissement etablissement() {
        return ouverture.etablissement();
    }

    /** Protocole de télésurveillance de l'épisode; vide pour une prise en charge seule (ADR-0166). */
    public Optional<ProtocoleDuSuivi> protocole() {
        return ouverture.protocoleDuSuivi();
    }

    public Instant activeA() {
        return activeA;
    }

    public Optional<Instant> clotureA() {
        return Optional.ofNullable(clotureA);
    }

    public EtatSuivi etat() {
        return etat;
    }

    public Optional<IdentifiantEquipe> equipeResponsable() {
        return Optional.ofNullable(equipeResponsable);
    }

    public List<TransitionSuivi> transitions() {
        return Collections.unmodifiableList(transitions);
    }
}
