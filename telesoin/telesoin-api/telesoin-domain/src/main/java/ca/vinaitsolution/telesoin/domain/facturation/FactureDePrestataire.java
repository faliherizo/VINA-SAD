package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Une facture de prestataire reçue et rapprochée (critère 9.1, ADR-0067) : son numéro, sa période, ses lignes et leurs
 * écarts. Elle dit la version du format qui l'a lue — aucune, pour le format livré TFP1 (ADR-0110). Elle se décide une fois : approuvée — motivée si des écarts demeurent — ou contestée, avec un motif.
 */
public record FactureDePrestataire(UUID identifiant, IdentifiantEtablissement etablissement, UUID partenaire,
                                   String numero, LocalDate du, LocalDate au, String recuePar, Instant recueLe,
                                   List<RapprochementDeFacture.LigneRapprochee> lignes, Optional<Decision> decision,
                                   Optional<UUID> format) {

    public static final int MOTIF_MAXIMUM = 500;

    /** L'issue retenue. */
    public enum Issue {
        APPROUVEE,
        CONTESTEE
    }

    /** La décision : l'issue, le motif, qui et quand. */
    public record Decision(Issue issue, String motif, String par, Instant le) {

        public Decision {
            if (issue == null || par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.facturation.decision-facture-issue-auteur-instant",
                        "Une décision sur une facture a une issue, un auteur et un instant.");
            }
            motif = motif == null ? "" : motif.strip();
            if (motif.length() > MOTIF_MAXIMUM) {
                throw new RegleMetierViolee("refus.domaine.facturation.motif-tient-500-caracteres",
                        "Le motif tient en 500 caractères.");
            }
        }
    }

    /** Une facture lue au format livré (TFP1). */
    public FactureDePrestataire(UUID identifiant, IdentifiantEtablissement etablissement, UUID partenaire,
                                String numero, LocalDate du, LocalDate au, String recuePar, Instant recueLe,
                                List<RapprochementDeFacture.LigneRapprochee> lignes, Optional<Decision> decision) {
        this(identifiant, etablissement, partenaire, numero, du, au, recuePar, recueLe, lignes, decision,
                Optional.empty());
    }

    public FactureDePrestataire {
        if (identifiant == null || etablissement == null || partenaire == null || du == null || au == null
                || recuePar == null || recuePar.isBlank() || recueLe == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.facture-nomme-son-prestataire-sa-periode-recue",
                    "Une facture nomme son prestataire, sa période et qui l'a reçue.");
        }
        numero = numero == null ? "" : numero.strip();
        if (numero.isEmpty() || numero.length() > 60) {
            throw new RegleMetierViolee("refus.domaine.facturation.numero-facture-tient-1-60-caracteres",
                    "Le numéro de la facture tient en 1 à 60 caractères.");
        }
        if (au.isBefore(du)) {
            throw new RegleMetierViolee("refus.domaine.facturation.periode-facturee-finit-avant-avoir-commence",
                    "La période facturée ne finit pas avant d'avoir commencé.");
        }
        lignes = List.copyOf(lignes);
        if (lignes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.facturation.facture-porte-moins-ligne",
                    "Une facture porte au moins une ligne.");
        }
        decision = decision == null ? Optional.empty() : decision;
    }

    public long montantFacture() {
        return lignes.stream().mapToLong(ligne -> ligne.ligne().montantEnCents()).sum();
    }

    public long montantEnEcart() {
        return lignes.stream().filter(ligne -> !ligne.concorde()).mapToLong(ligne -> ligne.ligne().montantEnCents())
                .sum();
    }

    public long lignesEnEcart() {
        return lignes.stream().filter(ligne -> !ligne.concorde()).count();
    }

    /** La facture décidée; une seconde décision, une contestation sans motif ou une approbation d'écarts sans motif sont refusées. */
    public FactureDePrestataire decider(Decision retenue) {
        if (decision.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.facturation.facture-deja-decidee",
                    "Cette facture est déjà décidée.");
        }
        if (retenue.motif().isEmpty() && (retenue.issue() == Issue.CONTESTEE || lignesEnEcart() > 0)) {
            throw new RegleMetierViolee("refus.domaine.facturation.contester-facture-approuver-malgre-ses-ecarts",
                    "Contester une facture, ou l'approuver malgré ses écarts, exige un motif.");
        }
        return new FactureDePrestataire(identifiant, etablissement, partenaire, numero, du, au, recuePar, recueLe,
                lignes, Optional.of(retenue), format);
    }
}
