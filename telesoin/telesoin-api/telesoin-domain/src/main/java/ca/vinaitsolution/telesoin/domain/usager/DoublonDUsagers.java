package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Deux dossiers qui pourraient être la même personne (critère 19.7, ADR-0065) : signalés par l'index patient (fusion
 * A40, lien A24) ou par un rapprochement contradictoire. Rien ne se fusionne d'office : une personne décide. La fusion
 * désigne le dossier conservé et celui qui y est versé, sans rien effacer ni déplacer — d'où son annulation contrôlée,
 * motivée, qui rend les deux dossiers à leur état d'avant. Chaque décision s'ajoute, rien ne se réécrit.
 *
 * @param conserve le dossier qui demeure (le survivant d'une fusion A40)
 * @param verse    le dossier versé dans le premier
 */
public record DoublonDUsagers(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager conserve,
                              IdentifiantUsager verse, Origine origine, Optional<UUID> message, Instant signaleLe,
                              List<Decision> decisions) {

    public static final int MOTIF_MAXIMUM = 500;

    /** D'où vient le signalement. */
    public enum Origine {
        FUSION_A40("Fusion reçue de l'index patient (A40)"),
        LIEN_A24("Lien reçu de l'index patient (A24)"),
        RAPPROCHEMENT("Identifiants contradictoires au rapprochement");

        private final String enClair;

        Origine(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    /** Où en est le doublon. */
    public enum Etat {
        PROPOSE("À décider"),
        FUSIONNE("Fusionné"),
        ECARTE("Écarté : personnes distinctes"),
        ANNULE("Fusion annulée");

        private final String enClair;

        Etat(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    /** Une décision : l'état qui en résulte, le motif, qui et quand. */
    public record Decision(Etat etat, String motif, String par, Instant le) {

        public Decision {
            if (etat == null || etat == Etat.PROPOSE || par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.usager.decision-doublon-issue-auteur-instant",
                        "Une décision sur un doublon a une issue, un auteur et un instant.");
            }
            motif = motif == null ? "" : motif.strip();
            if (motif.isEmpty() || motif.length() > MOTIF_MAXIMUM) {
                throw new RegleMetierViolee("refus.domaine.usager.decision-doublon-motivee-500-caracteres-plus",
                        "Une décision sur un doublon est motivée, en 500 caractères au plus.");
            }
        }
    }

    public DoublonDUsagers {
        if (identifiant == null || etablissement == null || conserve == null || verse == null || origine == null
                || signaleLe == null) {
            throw new RegleMetierViolee("refus.domaine.usager.doublon-nomme-deux-dossiers-son-origine-sa-date",
                    "Un doublon nomme deux dossiers, son origine et sa date.");
        }
        if (conserve.equals(verse)) {
            throw new RegleMetierViolee("refus.domaine.usager.dossier-doublon-lui-meme",
                    "Un dossier n'est pas le doublon de lui-même.");
        }
        message = message == null ? Optional.empty() : message;
        decisions = decisions == null ? List.of() : List.copyOf(decisions);
    }

    public Etat etat() {
        return decisions.isEmpty() ? Etat.PROPOSE : decisions.getLast().etat();
    }

    /** Fusionner un doublon proposé. */
    public DoublonDUsagers fusionner(String motif, String par, Instant le) {
        return decider(Etat.PROPOSE, new Decision(Etat.FUSIONNE, motif, par, le));
    }

    /** Écarter un doublon proposé : ce sont deux personnes. */
    public DoublonDUsagers ecarter(String motif, String par, Instant le) {
        return decider(Etat.PROPOSE, new Decision(Etat.ECARTE, motif, par, le));
    }

    /** Annuler une fusion : les deux dossiers redeviennent distincts. */
    public DoublonDUsagers annuler(String motif, String par, Instant le) {
        return decider(Etat.FUSIONNE, new Decision(Etat.ANNULE, motif, par, le));
    }

    /** Le doublon concerne-t-il ces deux dossiers, dans un sens ou dans l'autre ? */
    public boolean concerne(IdentifiantUsager un, IdentifiantUsager autre) {
        return conserve.equals(un) && verse.equals(autre) || conserve.equals(autre) && verse.equals(un);
    }

    private DoublonDUsagers decider(Etat attendu, Decision decision) {
        if (etat() != attendu) {
            throw new RegleMetierViolee("refus.domaine.usager.doublon-geste-applique",
                    "Ce doublon est « {{enClair}} » : ce geste ne s'y applique pas.",
                    ParametreDeRefus.texte("enClair", String.valueOf(etat().enClair())));
        }
        List<Decision> suite = new ArrayList<>(decisions);
        suite.add(decision);
        return new DoublonDUsagers(identifiant, etablissement, conserve, verse, origine, message, signaleLe, suite);
    }
}
