package ca.vinaitsolution.telesoin.domain.alerte;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Alerte clinique, du déclenchement à la fermeture.
 *
 * <p><strong>Le seuil appliqué est recopié dans l'alerte</strong>, jamais référencé (décision
 * d'architecture AD-03). Ajuster les seuils d'un usager en cours de projet ne modifie donc aucune
 * alerte passée : c'est la réponse à la question 15 de l'avis, et la condition de validité de
 * l'évaluation, pas une commodité d'implémentation.
 *
 * <p>Chaque transition d'état est conservée avec son horodatage et son auteur — les quatorze champs
 * exigés à la section 17.1 de l'avis sont tous dérivables de cet agrégat.
 */
public final class Alerte {

    /**
     * Référentiel des motifs de fermeture, administré par l'établissement (FONC-T03, ex-énumération
     * {@code Disposition}) : le résultat documenté à la fermeture (section 17.1 de l'avis).
     */
    public static final String REFERENTIEL_DU_MOTIF_DE_FERMETURE = "motif-de-fermeture-d-alerte";

    /**
     * Attribut booléen d'un motif : l'alerte s'est révélée un faux positif. C'est l'indicateur qui
     * pilote le recalibrage des seuils à 4, 8 et 12 semaines, et donc la survie du projet face à la
     * fatigue d'alerte — une disposition à part entière, non une note libre. Un motif qui ne le porte
     * pas ne compte pas comme faux positif : compter à tort pousserait à relâcher des seuils.
     */
    public static final String EST_UN_FAUX_POSITIF = "estUnFauxPositif";

    private final UUID identifiant;
    private final SignalementAlerte signalement;
    private final Instant genereeA;
    private final List<TransitionAlerte> transitions = new ArrayList<>();

    private EtatAlerte etat = EtatAlerte.GENEREE;
    private IdentifiantEquipe equipeResponsable;
    private String intervenantResponsable;
    private IdentifiantValeur disposition;
    private boolean fauxPositif;
    private Instant consulteeA;
    private Instant priseEnChargeA;
    private Instant fermeeA;

    private Alerte(UUID identifiant, SignalementAlerte signalement, Instant genereeA) {
        this.identifiant = Objects.requireNonNull(identifiant);
        this.signalement = Objects.requireNonNull(signalement);
        if (genereeA == null) {
            throw new RegleMetierViolee("refus.domaine.alerte.horodatage-generation-alerte-obligatoire",
                    "L'horodatage de génération d'une alerte est obligatoire.");
        }
        this.genereeA = genereeA;
        this.equipeResponsable = signalement.equipeResponsable();
        this.transitions.add(new TransitionAlerte(EtatAlerte.GENEREE, genereeA, "systeme",
                signalement.motif()));
    }

    public static Alerte generer(SignalementAlerte signalement, Instant genereeA) {
        return new Alerte(UUID.randomUUID(), signalement, genereeA);
    }

    /**
     * Reconstitution depuis la persistance — réservée aux adaptateurs d'infrastructure. Les
     * transitions fournies remplacent celle créée à la construction : on restitue l'histoire telle
     * qu'elle a été enregistrée, on ne la rejoue pas.
     */
    public static Alerte reconstituer(UUID identifiant, SignalementAlerte signalement,
                                      Instant genereeA, EtatPersisteAlerte etatPersiste) {
        Alerte alerte = new Alerte(identifiant, signalement, genereeA);
        alerte.etat = Objects.requireNonNull(etatPersiste.etat());
        alerte.intervenantResponsable = etatPersiste.intervenantResponsable();
        alerte.disposition = etatPersiste.disposition();
        alerte.fauxPositif = etatPersiste.fauxPositif();
        alerte.consulteeA = etatPersiste.consulteeA();
        alerte.priseEnChargeA = etatPersiste.priseEnChargeA();
        alerte.fermeeA = etatPersiste.fermeeA();
        if (!etatPersiste.transitions().isEmpty()) {
            alerte.transitions.clear();
            alerte.transitions.addAll(etatPersiste.transitions());
        }
        return alerte;
    }

    /** Première consultation par un intervenant autorisé — distincte de la prise en charge. */
    public void consulter(String intervenant, Instant maintenant) {
        if (etat != EtatAlerte.GENEREE) {
            return; // La consultation n'est enregistrée qu'une fois ; les suivantes sont sans effet.
        }
        transitionner(EtatAlerte.CONSULTEE, intervenant, maintenant, null);
        consulteeA = maintenant;
    }

    public void prendreEnCharge(String intervenant, Instant maintenant) {
        exigerIntervenant(intervenant);
        transitionner(EtatAlerte.PRISE_EN_CHARGE, intervenant, maintenant, null);
        intervenantResponsable = intervenant;
        priseEnChargeA = maintenant;
    }

    /** Escalade sur délai de prise en charge dépassé ou sur aggravation clinique. */
    public void escalader(String auteur, String justification, Instant maintenant) {
        transitionner(EtatAlerte.ESCALADEE, auteur, maintenant, justification);
    }

    /**
     * Ferme l'alerte sur un motif lu dans le référentiel de l'établissement.
     *
     * <p>Le faux positif se décide ici, sur l'attribut {@link #EST_UN_FAUX_POSITIF} du motif, et se
     * conserve avec l'alerte : changer plus tard l'attribut d'un motif ne réécrit pas le taux de faux
     * positifs d'une période déjà évaluée — la raison même qui fait recopier le seuil appliqué.
     */
    public void fermer(ValeurDeReferentiel motif, String note, String intervenant, Instant maintenant) {
        exigerIntervenant(intervenant);
        if (motif == null) {
            throw new RegleMetierViolee("refus.domaine.alerte.fermeture-alerte-exige-disposition-documentee",
                    "La fermeture d'une alerte exige une disposition documentée.");
        }
        transitionner(EtatAlerte.FERMEE, intervenant, maintenant, note);
        disposition = motif.id();
        fauxPositif = motif.attributVrai(EST_UN_FAUX_POSITIF);
        fermeeA = maintenant;
    }

    public void reattribuer(IdentifiantEquipe nouvelleEquipe, String auteur, Instant maintenant) {
        if (etat.estTerminal()) {
            throw new RegleMetierViolee("refus.domaine.alerte.alerte-fermee-peut-plus-etre-reattribuee",
                    "Une alerte fermée ne peut plus être réattribuée.");
        }
        equipeResponsable = nouvelleEquipe;
        transitions.add(new TransitionAlerte(etat, maintenant, auteur,
                "Réattribution à l'équipe " + nouvelleEquipe));
    }

    /** Le délai de prise en charge livré pour ce niveau est-il dépassé ? */
    public boolean exigeEscalade(Instant maintenant) {
        return exigeEscalade(maintenant, Duration.ofMinutes(niveau().delaiPriseEnChargeMinutes()));
    }

    /**
     * Le délai de prise en charge que l'établissement fixe pour ce niveau est-il dépassé (ADR-0108) ?
     *
     * @param delai délai attendu pour le niveau de cette alerte, paramètre de l'établissement
     */
    public boolean exigeEscalade(Instant maintenant, Duration delai) {
        if (etat == EtatAlerte.PRISE_EN_CHARGE || etat.estTerminal() || etat == EtatAlerte.ESCALADEE) {
            return false;
        }
        return Duration.between(genereeA, maintenant).toMinutes() > delai.toMinutes();
    }

    private void transitionner(EtatAlerte cible, String auteur, Instant maintenant, String note) {
        if (!etat.peutAllerVers(cible)) {
            throw new RegleMetierViolee("refus.domaine.alerte.transition-alerte-interdite",
                    "Transition d'alerte interdite : {{etat}} -> {{cible}}.",
                    ParametreDeRefus.texte("etat", String.valueOf(etat)),
                    ParametreDeRefus.texte("cible", String.valueOf(cible)));
        }
        etat = cible;
        transitions.add(new TransitionAlerte(cible, maintenant, auteur, note));
    }

    private void exigerIntervenant(String intervenant) {
        if (intervenant == null || intervenant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.alerte.intervenant-doit-etre-identifie-tracabilite",
                    "L'intervenant doit être identifié — la traçabilité l'exige.");
        }
    }

    public Optional<Duration> delaiAvantConsultation() {
        return Optional.ofNullable(consulteeA).map(instant -> Duration.between(genereeA, instant));
    }

    public Optional<Duration> delaiAvantPriseEnCharge() {
        return Optional.ofNullable(priseEnChargeA).map(instant -> Duration.between(genereeA, instant));
    }

    public Optional<Duration> delaiAvantFermeture() {
        return Optional.ofNullable(fermeeA).map(instant -> Duration.between(genereeA, instant));
    }

    /** Décidé à la fermeture, sur l'attribut du motif retenu; faux tant que l'alerte est ouverte. */
    public boolean estFauxPositif() {
        return fauxPositif;
    }

    public UUID identifiant() {
        return identifiant;
    }

    public SignalementAlerte signalement() {
        return signalement;
    }

    public IdentifiantUsager usager() {
        return signalement.usager();
    }

    public IdentifiantEtablissement etablissement() {
        return signalement.etablissement();
    }

    public String codeRegle() {
        return signalement.codeRegle();
    }

    public String motif() {
        return signalement.motif();
    }

    public NiveauAlerte niveau() {
        return signalement.niveau();
    }

    public Parametre parametre() {
        return signalement.parametre();
    }

    public BigDecimal valeurDeclenchante() {
        return signalement.valeurDeclenchante();
    }

    /** Seuil tel qu'il s'appliquait au moment de la génération — jamais le seuil courant. */
    public Optional<Seuil> seuilApplique() {
        return signalement.seuilEventuel();
    }

    public int numeroVersionSeuils() {
        return signalement.numeroVersionSeuils();
    }

    public Optional<UUID> mesureDeclenchante() {
        return Optional.ofNullable(signalement.mesureDeclenchante());
    }

    public Instant genereeA() {
        return genereeA;
    }

    public EtatAlerte etat() {
        return etat;
    }

    public Optional<IdentifiantEquipe> equipeResponsable() {
        return Optional.ofNullable(equipeResponsable);
    }

    public Optional<String> intervenantResponsable() {
        return Optional.ofNullable(intervenantResponsable);
    }

    /** Motif de fermeture : valeur du référentiel {@link #REFERENTIEL_DU_MOTIF_DE_FERMETURE}. */
    public Optional<IdentifiantValeur> disposition() {
        return Optional.ofNullable(disposition);
    }

    public List<TransitionAlerte> transitions() {
        return Collections.unmodifiableList(transitions);
    }
}
