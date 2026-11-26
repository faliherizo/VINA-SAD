package ca.vinaitsolution.telesoin.domain.mesure;

import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Occurrence de mesure planifiée par un protocole : « ce paramètre, pour cet usager, à cette
 * échéance, avec cette tolérance ».
 *
 * <p><strong>C'est la pièce maîtresse de l'architecture</strong> (décision AD-04). En matérialisant
 * l'attendu <em>avant</em> l'événement, la plateforme peut affirmer qu'une mesure manque — ce qu'un
 * simple flux de mesures reçues ne permet jamais. De cette occurrence découlent :
 *
 * <ul>
 *   <li>la distinction mesure non prise / mesure non transmise (question 5 de l'avis) ;</li>
 *   <li>le taux de transmissions complètes par type d'objet (question 7) ;</li>
 *   <li>la mesure de l'adhésion, distincte de celle des barrières de connectivité (question 12).</li>
 * </ul>
 *
 * <p>Agrégat mutable dont chaque transition est explicite et horodatée.
 */
public final class MesureAttendue {

    private final UUID identifiant;
    private final PlanificationMesure planification;

    private StatutMesureAttendue statut;
    private Instant resolueA;
    private UUID mesureRattachee;
    private Instant basculeRetroactiveA;

    private MesureAttendue(UUID identifiant, PlanificationMesure planification) {
        this.identifiant = Objects.requireNonNull(identifiant);
        this.planification = Objects.requireNonNull(planification);
        this.statut = StatutMesureAttendue.PLANIFIEE;
    }

    public static MesureAttendue planifier(PlanificationMesure planification) {
        return new MesureAttendue(UUID.randomUUID(), planification);
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs d'infrastructure. */
    public static MesureAttendue reconstituer(UUID identifiant, PlanificationMesure planification,
                                              EtatPersisteOccurrence etatPersiste) {
        MesureAttendue attendue = new MesureAttendue(identifiant, planification);
        attendue.statut = Objects.requireNonNull(etatPersiste.statut());
        attendue.resolueA = etatPersiste.resolueA();
        attendue.mesureRattachee = etatPersiste.mesureRattachee();
        attendue.basculeRetroactiveA = etatPersiste.basculeRetroactiveA();
        return attendue;
    }

    /** Fenêtre de tolérance autour de l'échéance. Une mesure y est rattachable, hors d'elle non. */
    public FenetreTemporelle fenetre() {
        return planification.fenetre();
    }

    /**
     * Marque l'occurrence comme non prise lorsque sa fenêtre est close sans qu'aucune donnée ne soit
     * parvenue. Appelée par l'ordonnanceur, jamais par une action utilisateur.
     *
     * @return {@code true} si l'occurrence vient de basculer en {@link StatutMesureAttendue#NON_PRISE}
     */
    public boolean echoir(Instant maintenant) {
        if (statut != StatutMesureAttendue.PLANIFIEE || !maintenant.isAfter(fenetre().fin())) {
            return false;
        }
        statut = StatutMesureAttendue.NON_PRISE;
        resolueA = maintenant;
        return true;
    }

    /**
     * Tente de rattacher une mesure reçue à cette occurrence.
     *
     * <p>Deux issues, et c'est toute la subtilité demandée par la question 5 de l'avis :
     * <ul>
     *   <li>l'occurrence était encore planifiée — la mesure arrive à temps, elle est
     *       {@link StatutMesureAttendue#SATISFAITE} ;</li>
     *   <li>l'occurrence avait déjà été déclarée non prise — la mesure porte pourtant un horodatage
     *       de prise dans la fenêtre : elle avait donc bien été prise, c'est la transmission qui a
     *       échoué. L'occurrence bascule <strong>rétroactivement</strong> en
     *       {@link StatutMesureAttendue#PRISE_NON_TRANSMISE}, et cette bascule est elle-même
     *       horodatée pour que l'analyse puisse la distinguer d'une résolution immédiate.</li>
     * </ul>
     *
     * @return {@code true} si la mesure a été rattachée
     */
    public boolean rapprocher(Mesure mesure, Instant maintenant) {
        if (!estRattachable(mesure)) {
            return false;
        }
        if (statut == StatutMesureAttendue.PLANIFIEE) {
            statut = StatutMesureAttendue.SATISFAITE;
            resolueA = maintenant;
            mesureRattachee = mesure.identifiant();
            return true;
        }
        statut = StatutMesureAttendue.PRISE_NON_TRANSMISE;
        basculeRetroactiveA = maintenant;
        mesureRattachee = mesure.identifiant();
        return true;
    }

    /** Annule l'occurrence — suspension du suivi, clôture, ou changement de version de protocole. */
    public void annuler(Instant maintenant) {
        if (statut.estResolue()) {
            throw new RegleMetierViolee("refus.domaine.mesure.occurrence-deja-resolue-peut-etre-annulee",
                    "Une occurrence déjà résolue ne peut pas être annulée.");
        }
        statut = StatutMesureAttendue.ANNULEE;
        resolueA = maintenant;
    }

    private boolean estRattachable(Mesure mesure) {
        return mesure != null
                && mesure.usager().equals(usager())
                && mesure.parametre() == parametre()
                && fenetre().contient(mesure.priseA())
                && (statut == StatutMesureAttendue.PLANIFIEE || statut == StatutMesureAttendue.NON_PRISE);
    }

    public UUID identifiant() {
        return identifiant;
    }

    public PlanificationMesure planification() {
        return planification;
    }

    public IdentifiantUsager usager() {
        return planification.usager();
    }

    public IdentifiantEtablissement etablissement() {
        return planification.etablissement();
    }

    public Parametre parametre() {
        return planification.parametre();
    }

    public Instant echeance() {
        return planification.echeance();
    }

    public Duration tolerance() {
        return planification.tolerance();
    }

    public int numeroVersionProtocole() {
        return planification.numeroVersionProtocole();
    }

    public StatutMesureAttendue statut() {
        return statut;
    }

    public Optional<Instant> resolueA() {
        return Optional.ofNullable(resolueA);
    }

    public Optional<UUID> mesureRattachee() {
        return Optional.ofNullable(mesureRattachee);
    }

    /** Horodatage de la bascule rétroactive non prise -> prise mais non transmise, s'il y en a eu une. */
    public Optional<Instant> basculeRetroactiveA() {
        return Optional.ofNullable(basculeRetroactiveA);
    }
}
