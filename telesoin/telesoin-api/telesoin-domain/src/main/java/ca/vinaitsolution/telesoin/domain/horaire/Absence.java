package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Une absence d'un intervenant sur une période (critère 5.1 du Devis, ADR-0033) : son type, tiré du
 * référentiel « type-d-absence » que l'établissement administre, et un motif facultatif.
 *
 * <p>La période est en instants : une absence partielle — un rendez-vous de 13 h à 15 h — retire deux
 * heures d'un quart sans toucher au reste. Une absence se déclare aussi après coup (une journée de
 * maladie se déclare souvent le lendemain), contrairement à l'horaire : elle constate un fait, elle ne
 * réécrit pas un plan. Elle s'annule avec un motif, sans s'effacer.
 *
 * <p>Le Devis ne demande pas d'approbation des absences (critère 5.1); aucune règle de convention
 * collective n'est supposée. L'absence déclarée compte dès sa déclaration.
 */
public record Absence(UUID identifiant, IdentifiantEtablissement etablissement, String intervenant,
                      IdentifiantValeur type, Intervalle periode, String motif, String declareePar,
                      Instant declareeA, Annulation annulation) {

    public Absence {
        if (identifiant == null || etablissement == null || declareePar == null || declareePar.isBlank()
                || declareeA == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.absence-appartient-etablissement-nomme-declaree",
                    "Une absence appartient à un établissement, et nomme qui l'a déclarée et quand.");
        }
        if (intervenant == null || intervenant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.horaire.absence-nomme-son-intervenant",
                    "Une absence nomme son intervenant.");
        }
        if (type == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.absence-type-choisissez-liste",
                    "Une absence a un type : choisissez-le dans la liste.");
        }
        if (periode == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.absence-debut-fin",
                    "Une absence a un début et une fin.");
        }
        intervenant = intervenant.strip();
        motif = motif == null || motif.isBlank() ? null : motif.strip();
        if (motif != null && motif.length() > Annulation.MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.horaire.motif-tient-caracteres",
                    "Le motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(Annulation.MOTIF_MAXIMAL)));
        }
    }

    public boolean estActive() {
        return annulation == null;
    }

    public Optional<Annulation> annulationEventuelle() {
        return Optional.ofNullable(annulation);
    }

    /** La même absence, annulée; une seule annulation, jamais réécrite. */
    public Absence annuler(Annulation annulation) {
        if (!estActive()) {
            throw new RegleMetierViolee("refus.domaine.horaire.absence-deja-annulee",
                    "Cette absence est déjà annulée.");
        }
        return new Absence(identifiant, etablissement, intervenant, type, periode, motif, declareePar, declareeA,
                annulation);
    }
}
