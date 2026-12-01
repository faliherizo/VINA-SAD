package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.rapport.DepotRapports;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.Rapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Production des rapports (AD-26) : agrégation des mêmes faits que l'extraction.
 *
 * <p>Chaque rapport est recalculé à la demande. Sur les volumes du projet — 400 usagers — le coût est
 * négligeable, et cela dispense d'un cache dont chaque défaut d'invalidation produirait un chiffre
 * faux affiché avec assurance.
 */
@Repository
public class DepotRapportsJpa implements DepotRapports {

    private final Repositories.RapportRepository requetes;
    private final Clock horloge;
    private final DelaisDesDemandesJdbc delaisDesDemandes;
    private final IndicateursDAttenteDeLEtablissement attente;

    public DepotRapportsJpa(Repositories.RapportRepository requetes, Clock horloge,
                            DelaisDesDemandesJdbc delaisDesDemandes, IndicateursDAttenteDeLEtablissement attente) {
        this.requetes = requetes;
        this.horloge = horloge;
        this.delaisDesDemandes = delaisDesDemandes;
        this.attente = attente;
    }

    @Override
    @Transactional(readOnly = true)
    public Rapport produire(ContexteAutorisation contexte, TypeRapport type,
                            PortefeuilleRapport portefeuille) {
        String etablissement = contexte.etablissement().code();
        Instant debut = portefeuille.debut();
        Instant fin = portefeuille.fin();

        List<List<String>> lignes = switch (type) {
            case ACTIVITE_CLINIQUE -> activiteClinique(etablissement, debut, fin);
            case ADHESION -> adhesion(etablissement, debut, fin);
            case ALERTES -> alertes(etablissement, debut, fin);
            case DELAIS_DES_DEMANDES -> delaisDesDemandes.lignes(etablissement, portefeuille);
            case USAGERS_EN_ATTENTE_PREMIER_SERVICE -> attente.usagersEnAttente(contexte, portefeuille);
            case DUREE_ATTENTE_PREMIER_SERVICE -> attente.dureesDeLAttente(contexte, portefeuille);
            case PARC -> parc(etablissement);
            case UTILISATION -> utilisation(etablissement, debut, fin);
        };

        return new Rapport(type, portefeuille, lignes, horloge.instant());
    }

    private List<List<String>> activiteClinique(String etablissement, Instant debut, Instant fin) {
        return requetes.activiteClinique(etablissement, debut, fin).stream()
                .map(ligne -> List.of(
                        texte(ligne[0]),
                        ligne[1] == null ? "" : ligne[1].toString(),
                        nombre(ligne[2]),
                        nombre(ligne[3]),
                        nombre(ligne[4])))
                .toList();
    }

    private List<List<String>> adhesion(String etablissement, Instant debut, Instant fin) {
        // Les statuts arrivent en lignes séparées ; on les replie par protocole pour que chaque
        // ligne du rapport se lise seule, sans que le lecteur ait à faire l'addition lui-même.
        Map<String, long[]> parProtocole = new LinkedHashMap<>();
        for (Object[] ligne : requetes.adhesion(etablissement, debut, fin)) {
            String protocole = texte(ligne[0]);
            StatutMesureAttendue statut = (StatutMesureAttendue) ligne[1];
            long nombre = ((Number) ligne[2]).longValue();

            long[] compteurs = parProtocole.computeIfAbsent(protocole, cle -> new long[4]);
            compteurs[0] += nombre;
            switch (statut) {
                case SATISFAITE -> compteurs[1] += nombre;
                case NON_PRISE -> compteurs[2] += nombre;
                case PRISE_NON_TRANSMISE -> compteurs[3] += nombre;
                default -> {
                    // PLANIFIEE et ANNULEE ne sont pas des occurrences échues : elles comptent dans
                    // le total mais ne se rangent dans aucune des trois causes.
                }
            }
        }

        List<List<String>> lignes = new ArrayList<>();
        parProtocole.forEach((protocole, compteurs) -> lignes.add(List.of(
                protocole,
                String.valueOf(compteurs[0]),
                String.valueOf(compteurs[1]),
                String.valueOf(compteurs[2]),
                String.valueOf(compteurs[3]),
                pourcentage(compteurs[1], compteurs[0]))));
        return lignes;
    }

    private List<List<String>> alertes(String etablissement, Instant debut, Instant fin) {
        Map<String, List<Long>> delaisParNiveau = new LinkedHashMap<>();
        for (Object[] ligne : requetes.delaisDePriseEnCharge(etablissement, debut, fin)) {
            String niveau = texte(ligne[0]);
            Duration delai = Duration.between((Instant) ligne[1], (Instant) ligne[2]);
            delaisParNiveau.computeIfAbsent(niveau, cle -> new ArrayList<>()).add(delai.toMinutes());
        }

        return requetes.alertesParNiveau(etablissement, debut, fin).stream()
                .map(ligne -> {
                    String niveau = texte(ligne[0]);
                    return List.of(niveau, nombre(ligne[1]), nombre(ligne[2]),
                            String.valueOf(mediane(delaisParNiveau.get(niveau))), nombre(ligne[3]));
                })
                .toList();
    }

    private List<List<String>> parc(String etablissement) {
        return requetes.parc(etablissement).stream()
                .map(ligne -> List.of(texte(ligne[0]), texte(ligne[1]), nombre(ligne[2]),
                        nombre(ligne[3])))
                .toList();
    }

    private List<List<String>> utilisation(String etablissement, Instant debut, Instant fin) {
        return requetes.utilisation(etablissement, debut, fin).stream()
                .map(ligne -> {
                    ActeJournalise acte = (ActeJournalise) ligne[0];
                    return List.of(acte.name(), String.valueOf(acte.estClinique()), nombre(ligne[1]),
                            nombre(ligne[2]));
                })
                .toList();
    }

    /**
     * Médiane, non moyenne. Une seule alerte reprise trois jours plus tard suffit à faire doubler une
     * moyenne, et donnerait à croire à un problème systémique là où il y a un cas isolé.
     */
    private static long mediane(List<Long> valeurs) {
        if (valeurs == null || valeurs.isEmpty()) {
            return 0;
        }
        List<Long> triees = valeurs.stream().sorted(Comparator.naturalOrder()).toList();
        int milieu = triees.size() / 2;
        return triees.size() % 2 == 1 ? triees.get(milieu)
                : (triees.get(milieu - 1) + triees.get(milieu)) / 2;
    }

    private static String pourcentage(long partie, long total) {
        if (total == 0) {
            return "0.0";
        }
        return BigDecimal.valueOf(partie * 100.0 / total)
                .setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    private static String texte(Object valeur) {
        return valeur == null ? "" : valeur.toString();
    }

    private static String nombre(Object valeur) {
        return valeur == null ? "0" : String.valueOf(((Number) valeur).longValue());
    }
}
