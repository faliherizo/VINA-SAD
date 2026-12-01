package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * L'avis remis à un intervenant dont une intervention a changé de mains (critère 6.5 du Devis, ADR-0069) : elle lui
 * est confiée ou lui est retirée, par qui, quand et pourquoi. Il en prend connaissance une fois; l'avis ne se
 * réécrit pas autrement.
 *
 * @param debut le début prévu de l'intervention, pour que l'avis se lise sans ouvrir l'agenda
 */
public record AvisDAffectation(UUID identifiant, IdentifiantEtablissement etablissement, String intervenant,
                               UUID occurrence, Instant debut, Nature nature, String motif, String par, Instant le,
                               Optional<Instant> prisEnConnaissanceLe) {

    static final int MOTIF_MAXIMAL = 600;

    public enum Nature {
        CONFIEE("Intervention qui vous est confiée"),
        RETIREE("Intervention qui vous est retirée");

        private final String enClair;

        Nature(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    public AvisDAffectation {
        if (identifiant == null || etablissement == null || occurrence == null || debut == null || nature == null
                || le == null) {
            throw new RegleMetierViolee("refus.domaine.route.avis-nomme-intervention-debut-nature-date",
                    "Un avis nomme son intervention, son début, sa nature et sa date.");
        }
        if (intervenant == null || intervenant.isBlank() || par == null || par.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.route.avis-nomme-intervenant-avise-auteur-changement",
                    "Un avis nomme l'intervenant avisé et l'auteur du changement.");
        }
        if (motif == null || motif.isBlank() || motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.route.avis-dit-pourquoi-caracteres-plus",
                    "Un avis dit pourquoi, en {{motifMaximal}} caractères au plus.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
        prisEnConnaissanceLe = prisEnConnaissanceLe == null ? Optional.empty() : prisEnConnaissanceLe;
    }

    public boolean estPrisEnConnaissance() {
        return prisEnConnaissanceLe.isPresent();
    }

    /** Pris en connaissance à cet instant; une seconde lecture garde la première date. */
    public AvisDAffectation prendreConnaissance(Instant maintenant) {
        if (estPrisEnConnaissance()) {
            return this;
        }
        return new AvisDAffectation(identifiant, etablissement, intervenant, occurrence, debut, nature, motif, par,
                le, Optional.of(maintenant));
    }
}
