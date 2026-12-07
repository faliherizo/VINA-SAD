package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.Geocodeur;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

/**
 * La proximité d'un remplaçant (US-598; Devis 6.5; addenda 2, Q11 : « le territoire d'intervention et, lorsque
 * l'information est disponible, la proximité ou le temps de déplacement »).
 *
 * <p>Le territoire du remplaçant est celui du point de service de son port d'attache, à défaut celui de l'équipe; il
 * se compare au territoire du point de service de l'équipe de l'intervention. Le trajet part de la dernière visite du
 * remplaçant terminée avant l'intervention, le même jour, à défaut de son port d'attache, et va au lieu de
 * l'intervention, sur le réseau routier (ADR-0062). Une seule matrice pour tous les remplaçants.
 *
 * <p>« Lorsque l'information est disponible » : un lieu que le géocodeur ne trouve pas, un moteur non configuré ou qui
 * ne répond pas laissent le trajet inconnu, sans empêcher la proposition — les contrôles de l'assignation décident
 * seuls de ce qui est proposable.
 */
final class ProximiteDesRemplacants {

    /** La proximité d'un remplaçant; le trajet en minutes, s'il est connu. */
    record Proximite(boolean memeTerritoire, OptionalLong trajetMinutes) {

        static final Proximite INCONNUE = new Proximite(false, OptionalLong.empty());
    }

    private static final long SECONDES_PAR_MINUTE = 60;

    private final AccesALaPlanification acces;
    private final RemplacerUnIntervenant.MoteursDeProximite moteurs;

    ProximiteDesRemplacants(AccesALaPlanification acces, RemplacerUnIntervenant.MoteursDeProximite moteurs) {
        this.acces = acces;
        this.moteurs = moteurs;
    }

    /** La proximité de chaque candidat; un candidat absent de la réponse n'a pas de proximité connue. */
    Map<String, Proximite> evaluer(ContexteAutorisation contexte, OccurrenceDIntervention occurrence, Equipe equipe,
                                   String lieu, List<String> candidats) {
        Optional<String> territoireVise = territoire(contexte, equipe.codePointDeService());
        Map<String, OptionalLong> trajets = trajets(contexte, occurrence, equipe, lieu, candidats);
        Map<String, Proximite> proximites = new HashMap<>();
        for (String candidat : candidats) {
            Optional<String> sien = moteurs.portsDAttache().de(contexte, candidat).map(PortDAttache::codeUnite)
                    .flatMap(code -> territoire(contexte, code)).or(() -> territoireVise);
            boolean meme = territoireVise.isPresent() && territoireVise.equals(sien);
            proximites.put(candidat, new Proximite(meme, trajets.getOrDefault(candidat, OptionalLong.empty())));
        }
        return proximites;
    }

    private Optional<String> territoire(ContexteAutorisation contexte, String codeUnite) {
        return acces.sources().organisation().pointDeService(contexte, codeUnite).map(PointDeService::codeTerritoire);
    }

    private Map<String, OptionalLong> trajets(ContexteAutorisation contexte, OccurrenceDIntervention occurrence,
                                              Equipe equipe, String lieu, List<String> candidats) {
        try {
            Optional<Coordonnees> arrivee = localiser(contexte, lieu);
            if (arrivee.isEmpty()) {
                return Map.of();
            }
            Map<String, Coordonnees> origines = origines(contexte, occurrence, equipe, candidats);
            List<String> ordre = new ArrayList<>(origines.keySet());
            List<Coordonnees> points = new ArrayList<>();
            points.add(arrivee.get());
            ordre.forEach(candidat -> points.add(origines.get(candidat)));
            if (ordre.isEmpty()) {
                return Map.of();
            }
            MatriceDeDeplacements matrice = moteurs.matrices().entre(points);
            Map<String, OptionalLong> trajets = new HashMap<>();
            for (int rang = 0; rang < ordre.size(); rang++) {
                long secondes = matrice.duree(rang + 1, 0);
                trajets.put(ordre.get(rang), secondes == MatriceDeDeplacements.INACCESSIBLE ? OptionalLong.empty()
                        : OptionalLong.of(Math.ceilDiv(secondes, SECONDES_PAR_MINUTE)));
            }
            return trajets;
        } catch (IllegalStateException moteurIndisponible) {
            // Q11 : « lorsque l'information est disponible » — sans moteur, le trajet reste inconnu.
            return Map.of();
        }
    }

    /** Le point de départ de chaque candidat qu'on sait localiser. */
    private Map<String, Coordonnees> origines(ContexteAutorisation contexte, OccurrenceDIntervention occurrence,
                                              Equipe equipe, List<String> candidats) {
        Intervalle avant = new Intervalle(occurrence.periode().debut().atZone(acces.fuseau(contexte)).toLocalDate()
                .atStartOfDay(acces.fuseau(contexte)).toInstant(), occurrence.periode().debut());
        List<OccurrenceDIntervention> precedentes = avant.debut().isBefore(avant.fin())
                ? acces.sources().interventions().deParticipants(contexte, Set.copyOf(candidats), avant) : List.of();
        Map<String, Coordonnees> origines = new HashMap<>();
        for (String candidat : candidats) {
            Optional<String> adresse = precedentes.stream()
                    .filter(precedente -> precedente.intervenants().contains(candidat))
                    .filter(precedente -> !precedente.periode().fin().isAfter(occurrence.periode().debut()))
                    .max(Comparator.comparing(precedente -> precedente.periode().fin()))
                    .map(precedente -> PlanifierLesInterventions.intervention(acces, contexte, precedente)
                            .caracteristiques().lieu())
                    .or(() -> portDAttache(contexte, equipe, candidat));
            adresse.flatMap(texte -> localiser(contexte, texte)).ifPresent(point -> origines.put(candidat, point));
        }
        return origines;
    }

    /** L'adresse du point de service du port d'attache du candidat, à défaut celle de l'équipe. */
    private Optional<String> portDAttache(ContexteAutorisation contexte, Equipe equipe, String candidat) {
        String code = moteurs.portsDAttache().de(contexte, candidat).map(PortDAttache::codeUnite)
                .orElse(equipe.codePointDeService());
        return acces.sources().organisation().pointDeService(contexte, code).map(PointDeService::adresse);
    }

    /** Une adresse localisée : le cache des lieux d'abord; sinon le géocodeur, dont la réponse est retenue. */
    private Optional<Coordonnees> localiser(ContexteAutorisation contexte, String adresse) {
        if (adresse == null || adresse.isBlank()) {
            return Optional.empty();
        }
        AdresseNormalisee cle = new AdresseNormalisee(adresse);
        Optional<Coordonnees> connue = moteurs.lieux().lieu(contexte.etablissement(), cle);
        if (connue.isPresent()) {
            return connue;
        }
        Geocodeur geocodeur = moteurs.geocodeur();
        Optional<Coordonnees> trouvee = geocodeur.geocoder(adresse);
        trouvee.ifPresent(point -> moteurs.lieux().retenir(contexte.etablissement(), cle, point,
                acces.horloge(contexte).instant()));
        return trouvee;
    }
}
