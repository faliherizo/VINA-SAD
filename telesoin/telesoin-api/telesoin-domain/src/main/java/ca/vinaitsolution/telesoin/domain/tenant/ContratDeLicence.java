package ca.vinaitsolution.telesoin.domain.tenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;

/**
 * Le contrat d'un établissement (DYN-SA-01, DYN-SA-08) : son lot, sa durée et ses options, sa région
 * d'hébergement, son plafond de licences.
 *
 * <p>Le plafond suit les bons de commande (Contrat 9.04); le relever est la seule dérogation, et
 * elle se trace comme toute administration de l'exploitation.
 *
 * @param plafondDeLicences nombre de comptes consommant une licence, ou {@code null} sans plafond
 * @param seuilDAlerte      pourcentage du plafond à partir duquel l'exploitation est alertée
 */
public record ContratDeLicence(IdentifiantEtablissement etablissement, String lot, LocalDate debut, LocalDate fin,
                               int optionsPrevues, int optionsExercees, Integer plafondDeLicences, int seuilDAlerte,
                               String regionDHebergement) {

    public ContratDeLicence {
        if (etablissement == null || debut == null || fin == null) {
            throw new RegleMetierViolee("refus.domaine.tenant.contrat-porte-etablissement-dates",
                    "Un contrat porte son établissement et ses dates.");
        }
        if (lot == null || lot.isBlank() || lot.strip().length() > 40) {
            throw new RegleMetierViolee("refus.domaine.tenant.contrat-porte-lot-40-caracteres-plus",
                    "Un contrat porte son lot (40 caractères au plus).");
        }
        if (!fin.isAfter(debut)) {
            throw new RegleMetierViolee("refus.domaine.tenant.fin-contrat-suit-debut",
                    "La fin du contrat suit son début.");
        }
        if (optionsPrevues < 0 || optionsPrevues > 10 || optionsExercees < 0 || optionsExercees > optionsPrevues) {
            throw new RegleMetierViolee("refus.domaine.tenant.options-exercees-depassent-options-prevues-10-plus",
                    "Les options exercées ne dépassent pas les options prévues (10 au plus).");
        }
        if (plafondDeLicences != null && plafondDeLicences < 0) {
            throw new RegleMetierViolee("refus.domaine.tenant.plafond-licences-positif",
                    "Un plafond de licences est positif.");
        }
        if (seuilDAlerte < 50 || seuilDAlerte > 100) {
            throw new RegleMetierViolee("refus.domaine.tenant.seuil-alerte-compris-entre-50-100",
                    "Le seuil d'alerte est compris entre 50 et 100 %.");
        }
        if (regionDHebergement == null || regionDHebergement.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.tenant.contrat-porte-region-hebergement-donnees-contrat-10",
                    "Un contrat porte la région d'hébergement de ses données (Contrat 10.23.04).");
        }
        lot = lot.strip();
    }

    /** Fin compte tenu des options d'un an déjà exercées. */
    public LocalDate finEffective() {
        return fin.plusYears(optionsExercees);
    }

    public ContratDeLicence exercerUneOption() {
        if (optionsExercees == optionsPrevues) {
            throw new RegleMetierViolee("refus.domaine.tenant.toutes-options-prevues-contrat-deja-exercees",
                    "Toutes les options prévues au contrat sont déjà exercées.");
        }
        return new ContratDeLicence(etablissement, lot, debut, fin, optionsPrevues, optionsExercees + 1,
                plafondDeLicences, seuilDAlerte, regionDHebergement);
    }

    /** Où en est la consommation des licences au regard du plafond. */
    public EtatDesLicences etatDesLicences(long consommees) {
        if (plafondDeLicences == null) {
            return new EtatDesLicences(consommees, null, false, false);
        }
        boolean atteint = consommees >= plafondDeLicences;
        boolean alerte = consommees * 100 >= (long) plafondDeLicences * seuilDAlerte;
        return new EtatDesLicences(consommees, plafondDeLicences, alerte, atteint);
    }

    /** @param plafond {@code null} sans plafond */
    public record EtatDesLicences(long consommees, Integer plafond, boolean alerte, boolean atteint) {
    }
}
