package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Une ligne de l'historique d'une demande (critères 2.2 et 2.3, ADR-0029), immuable et conservée en
 * ajout seul.
 *
 * <p>Deux instants, parce qu'ils diffèrent : {@code survenueA} dit quand le fait a eu lieu —
 * la demande reçue la veille par télécopieur, la première visite faite avant d'être consignée —, et
 * {@code consigneA} quand il a été inscrit. Les délais du critère 2.3 se calculent sur le premier; la
 * traçabilité se lit sur le second.
 *
 * @param nature       ce que la ligne consigne
 * @param etat         état de la demande après la ligne (code de la version du cycle)
 * @param natureEtat   nature de cet état : les jalons se lisent par elle, non par le code de l'état
 * @param transition   transition empruntée; présente pour la seule nature {@link Nature#TRANSITION}
 * @param changement   valeurs avant et après (intervenant, priorité, équipe, échéance…); aucun pour une
 *                     transition ou la réception
 */
public record EvenementDeDemande(UUID identifiant, Nature nature, String etat, NatureDeDemande natureEtat,
                                 String transition, int versionDuCycle, Changement changement, String motif,
                                 Imputation imputation) {

    static final int MOTIF_MAXIMAL = 512;

    /** Ce qu'une ligne consigne. Les jalons du critère 2.3 sont la réception, l'assignation, la première
     * intervention et la prise en charge — cette dernière, une transition vers un état « en cours ». */
    public enum Nature {
        RECEPTION, TRANSITION, ASSIGNATION, PRIORISATION, ECHEANCE, COMPLETUDE, PREMIERE_INTERVENTION, ORIENTATION
    }

    /** Valeur avant et après un changement; l'une ou l'autre peut manquer, jamais les deux à la fois égales. */
    public record Changement(String avant, String apres) {

        public static final Changement AUCUN = new Changement(null, null);

        public Changement {
            avant = avant == null || avant.isBlank() ? null : avant.strip();
            apres = apres == null || apres.isBlank() ? null : apres.strip();
        }

        boolean estNul() {
            return Objects.equals(avant, apres);
        }
    }

    /** Qui a consigné la ligne, quand le fait est survenu, et quand il a été inscrit. */
    public record Imputation(String auteur, Instant survenueA, Instant consigneA) {

        public Imputation {
            if (auteur == null || auteur.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.demande.chaque-demande-imputable",
                        "Chaque pas d'une demande est imputable.");
            }
            Objects.requireNonNull(survenueA, "survenueA");
            Objects.requireNonNull(consigneA, "consigneA");
        }
    }

    public EvenementDeDemande {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(nature, "nature");
        Objects.requireNonNull(natureEtat, "natureEtat");
        Objects.requireNonNull(imputation, "imputation");
        if (etat == null || etat.isBlank() || versionDuCycle < 1) {
            throw new RegleMetierViolee("refus.domaine.demande.ligne-historique-dit-demande-sous-quelle-version",
                    "Une ligne d'historique dit où est la demande, sous quelle version du cycle.");
        }
        if ((nature == Nature.TRANSITION) != (transition != null)) {
            throw new RegleMetierViolee("refus.domaine.demande.seule-transition-cycle-nomme-transition",
                    "Seule une transition du cycle nomme la transition empruntée.");
        }
        changement = changement == null ? Changement.AUCUN : changement;
        motif = motif == null || motif.isBlank() ? null : motif.strip();
        if (motif != null && motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.demande.motif-tient-caracteres",
                    "Un motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
    }

    public String auteur() {
        return imputation.auteur();
    }

    public Instant survenueA() {
        return imputation.survenueA();
    }

    /** Vrai si la ligne est le jalon de prise en charge : l'arrivée dans un état « en cours ». */
    public boolean estUnePriseEnCharge() {
        return nature == Nature.TRANSITION && natureEtat == NatureDeDemande.EN_COURS;
    }

    /** Vrai si la ligne confie la demande à un intervenant nommé — le jalon d'assignation. */
    public boolean estUneAssignation() {
        return nature == Nature.ASSIGNATION && changement.apres() != null;
    }
}
