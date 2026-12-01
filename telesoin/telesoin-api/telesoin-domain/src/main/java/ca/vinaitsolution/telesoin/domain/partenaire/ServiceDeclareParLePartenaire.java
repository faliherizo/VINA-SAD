package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un service que le partenaire déclare avoir rendu sur son mandat sans que l'établissement l'ait planifié (critère
 * 8.5, ADR-0081) : le jour, la durée et ce qui a été fait. L'équipe qui suit le mandat le reconnaît ou le conteste,
 * une seule fois; une contestation est motivée. Rien n'en est réécrit.
 */
public record ServiceDeclareParLePartenaire(UUID identifiant, IdentifiantEtablissement etablissement, UUID mandat,
                                            UUID partenaire, IdentifiantUsager usager, Prestation prestation,
                                            String declarePar, Instant declareLe, Optional<Decision> decision) {

    static final int TEXTE_MAXIMAL = 2000;
    static final int DUREE_MAXIMALE = 720;

    /** Ce que le partenaire dit avoir fait : le jour, la durée en minutes et la description. */
    public record Prestation(LocalDate rendu, int dureeEnMinutes, String description) {
        public Prestation {
            description = Coordonnees.nettoyer(description, TEXTE_MAXIMAL, "La description du service");
            if (rendu == null || description == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.service-declare-dit-jour-ete-rendu-ete-fait",
                        "Un service déclaré dit le jour où il a été rendu et ce qui a été fait.");
            }
            if (dureeEnMinutes < 1 || dureeEnMinutes > DUREE_MAXIMALE) {
                throw new RegleMetierViolee("refus.domaine.partenaire.duree-service-compte-1-minutes",
                        "La durée d'un service se compte de 1 à {{dureeMaximale}} minutes.",
                        ParametreDeRefus.texte("dureeMaximale", String.valueOf(DUREE_MAXIMALE)));
            }
        }
    }

    /** La décision de l'établissement : reconnu, ou contesté avec un motif; qui et quand. */
    public record Decision(boolean reconnu, String motif, String par, Instant le) {
        public Decision {
            motif = Coordonnees.nettoyer(motif, TEXTE_MAXIMAL, "Le motif");
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.decision-service-declare-imputable-datee",
                        "Une décision sur un service déclaré est imputable et datée.");
            }
            if (!reconnu && motif == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.contester-service-declare-exige-motif",
                        "Contester un service déclaré exige un motif.");
            }
        }
    }

    public ServiceDeclareParLePartenaire {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(etablissement, "etablissement");
        Objects.requireNonNull(mandat, "mandat");
        Objects.requireNonNull(partenaire, "partenaire");
        Objects.requireNonNull(usager, "usager");
        Objects.requireNonNull(prestation, "prestation");
        decision = decision == null ? Optional.empty() : decision;
        if (declarePar == null || declarePar.isBlank() || declareLe == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.service-declare-imputable-date",
                    "Un service déclaré est imputable et daté.");
        }
    }

    /**
     * Déclare un service rendu sur un mandat en cours, au plus tôt le jour où le mandat a été confié et au plus tard
     * aujourd'hui.
     */
    public static ServiceDeclareParLePartenaire declarer(UUID identifiant, Mandat mandat, Prestation prestation,
                                                         Declaration declaration) {
        mandat.exigerEnCours();
        if (prestation.rendu().isAfter(declaration.aujourdhui())) {
            throw new RegleMetierViolee("refus.domaine.partenaire.service-declare-fois-rendu-avance",
                    "Un service se déclare une fois rendu, pas à l'avance.");
        }
        if (prestation.rendu().isBefore(declaration.confieLe())) {
            throw new RegleMetierViolee("refus.domaine.partenaire.service-declare-rendu-apres-mandat-ete-confie",
                    "Un service déclaré est rendu après que le mandat a été confié.");
        }
        return new ServiceDeclareParLePartenaire(identifiant, mandat.etablissement(), mandat.identifiant(),
                mandat.partenaire(), mandat.usager(), prestation, declaration.par(), declaration.le(),
                Optional.empty());
    }

    /** Qui déclare, quand, le jour qu'il est chez l'établissement et celui où le mandat a été confié. */
    public record Declaration(String par, Instant le, LocalDate aujourdhui, LocalDate confieLe) {
    }

    public boolean estDecide() {
        return decision.isPresent();
    }

    /** Reconnaît ou conteste le service, une fois. */
    public ServiceDeclareParLePartenaire decider(Decision laDecision) {
        Objects.requireNonNull(laDecision, "decision");
        if (estDecide()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.service-declare-deja-ete-reconnu-conteste",
                    "Ce service déclaré a déjà été reconnu ou contesté.");
        }
        return new ServiceDeclareParLePartenaire(identifiant, etablissement, mandat, partenaire, usager, prestation,
                declarePar, declareLe, Optional.of(laDecision));
    }
}
