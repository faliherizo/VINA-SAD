package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Ce qu'il faut router un jour (critère 6.1, ADR-0062) : les intervenants disponibles — d'où ils partent, où ils
 * finissent, leur quart, leurs compétences — et les interventions à placer — où, combien de temps, dans quelle
 * fenêtre, avec quelles compétences, quelle priorité, et, si le répartiteur l'a décidé, chez quel intervenant
 * (verrou, critère 6.2).
 *
 * <p>Les points se numérotent dans un ordre fixe, que la matrice de déplacements suit : le départ puis l'arrivée de
 * chaque intervenant, dans l'ordre, puis chaque intervention.
 */
public record ProblemeDeRoutes(LocalDate jour, List<Ressource> ressources, List<Arret> arrets) {

    /** Un intervenant disponible ce jour-là. */
    public record Ressource(String intervenant, Coordonnees depart, Coordonnees arrivee, Instant debut, Instant fin,
                            Set<IdentifiantValeur> competences) {

        public Ressource {
            if (intervenant == null || intervenant.isBlank() || depart == null || arrivee == null) {
                throw new RegleMetierViolee("refus.domaine.route.intervenant-router-nomme-compte-depart-arrivee",
                        "Un intervenant à router nomme son compte, son départ et son arrivée.");
            }
            if (debut == null || fin == null || !fin.isAfter(debut)) {
                throw new RegleMetierViolee("refus.domaine.route.quart-intervenant-router-finit-apres-debut",
                        "Le quart d'un intervenant à router finit après son début.");
            }
            competences = competences == null ? Set.of() : Set.copyOf(competences);
        }

        /** Vrai si l'intervenant tient toutes ces compétences. */
        public boolean tient(Set<IdentifiantValeur> requises) {
            return competences.containsAll(requises);
        }
    }

    /** Une intervention à placer. */
    public record Arret(UUID occurrence, Coordonnees lieu, Duration duree, Instant debut, Instant fin,
                        Set<IdentifiantValeur> competences, int priorite, Optional<String> verrou) {

        public Arret {
            if (occurrence == null || lieu == null || duree == null || duree.isNegative() || duree.isZero()) {
                throw new RegleMetierViolee("refus.domaine.route.intervention-placer-porte-lieu-duree",
                        "Une intervention à placer porte son lieu et sa durée.");
            }
            if (debut == null || fin == null || fin.isBefore(debut)) {
                throw new RegleMetierViolee("refus.domaine.route.fenetre-intervention-placer-finit-apres-debut",
                        "La fenêtre d'une intervention à placer finit après son début.");
            }
            if (priorite < 0 || priorite > 100) {
                throw new RegleMetierViolee("refus.domaine.route.priorite-intervention-placer-va-0-100",
                        "La priorité d'une intervention à placer va de 0 à 100.");
            }
            competences = competences == null ? Set.of() : Set.copyOf(competences);
            verrou = verrou == null ? Optional.empty() : verrou;
        }
    }

    public ProblemeDeRoutes {
        if (jour == null) {
            throw new RegleMetierViolee("refus.domaine.route.probleme-routes-porte-jour",
                    "Un problème de routes porte son jour.");
        }
        ressources = List.copyOf(ressources == null ? List.of() : ressources);
        arrets = List.copyOf(arrets == null ? List.of() : arrets);
        Set<String> intervenants = new HashSet<>();
        for (Ressource ressource : ressources) {
            if (!intervenants.add(ressource.intervenant())) {
                throw new RegleMetierViolee("refus.domaine.route.intervenant-figure-fois-probleme-routes",
                        "Un intervenant ne figure qu'une fois au problème de routes.");
            }
        }
        Set<UUID> occurrences = new HashSet<>();
        for (Arret arret : arrets) {
            if (!occurrences.add(arret.occurrence())) {
                throw new RegleMetierViolee("refus.domaine.route.intervention-place-fois",
                        "Une intervention ne se place qu'une fois.");
            }
            arret.verrou().filter(verrou -> !intervenants.contains(verrou)).ifPresent(verrou -> {
                throw new RegleMetierViolee("refus.domaine.route.intervention-verrouillee-chez-absent-probleme",
                        "L'intervention est verrouillée chez « {{verrou}} », absent du problème.",
                        ParametreDeRefus.texte("verrou", String.valueOf(verrou)));
            });
        }
    }

    /** Les points dans l'ordre de la matrice : départ et arrivée de chaque intervenant, puis chaque intervention. */
    public List<Coordonnees> points() {
        List<Coordonnees> points = new ArrayList<>();
        ressources.forEach(ressource -> {
            points.add(ressource.depart());
            points.add(ressource.arrivee());
        });
        arrets.forEach(arret -> points.add(arret.lieu()));
        return List.copyOf(points);
    }

    /** Le rang du point de départ de cet intervenant; son arrivée est au rang suivant. */
    public int rangDuDepart(int ressource) {
        return 2 * ressource;
    }

    /** Le rang du point de cette intervention. */
    public int rangDeLArret(int arret) {
        return 2 * ressources.size() + arret;
    }

    /**
     * Pourquoi une intervention n'a pu être placée, en clair, pour la file des exceptions (critère 6.7) : aucune
     * compétence, aucune fenêtre dans un quart, ou plus de place.
     */
    public RaisonDeNonAffectation raison(Arret arret) {
        List<Ressource> candidates = ressources.stream().filter(ressource -> ressource.tient(arret.competences()))
                .filter(ressource -> arret.verrou().map(ressource.intervenant()::equals).orElse(true)).toList();
        if (candidates.isEmpty()) {
            return RaisonDeNonAffectation.AUCUN_INTERVENANT_COMPETENT;
        }
        boolean dansUnQuart = candidates.stream().anyMatch(ressource -> arret.debut().isBefore(ressource.fin())
                && arret.fin().isAfter(ressource.debut()));
        return dansUnQuart ? RaisonDeNonAffectation.PLUS_DE_PLACE : RaisonDeNonAffectation.HORS_DES_QUARTS;
    }
}
